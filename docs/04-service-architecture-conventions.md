# Service architecture conventions

Tài liệu này là rule bắt buộc khi tạo hoặc refactor service. Không trộn hai template trong cùng một service nếu chưa có ADR mới.

## 1. Bảng phân loại

| Service | Kiến trúc | Lý do |
|---|---|---|
| `catalog-service` | CQRS + Event Sourcing | Write có invariant Product/SKU; read cần document denormalized và filter linh hoạt |
| `order-service` | CQRS + Event Sourcing + Saga | Order có state machine, audit history, query view và workflow dài qua nhiều service |
| `inventory-service` | MVC/service-layer | Transaction tồn kho cần ACID/locking rõ, không cần read model riêng ở MVP |
| `cart-service` | MVC/service-layer | CRUD + TTL trên Redis, vòng đời đơn giản |
| `payment-service` | MVC/service-layer | Provider/webhook/state machine cần transaction và idempotency, chưa cần Event Sourcing |
| `notification-service` | MVC/service-layer + Kafka consumer | Consume, deduplicate, render template và gửi; không có query/write split đáng kể |

## 2. Template CQRS

```text
src/main/java/com/example/eshop/<context>/
├── command/
│   ├── aggregate/
│   ├── command/
│   ├── controller/
│   ├── data/
│   ├── event/
│   └── model/
├── query/
│   ├── controller/
│   ├── data/
│   ├── model/
│   ├── projection/
│   └── queries/
├── saga/                  # chỉ Order hoặc context thật sự có Saga
├── config/
└── shared/
```

### Mục đích từng package

| Package | Vai trò | Không được làm |
|---|---|---|
| `command/controller` | Nhận HTTP, validate request, lấy actor, tạo command, gọi `CommandGateway` | Chứa business rule hoặc gọi repository |
| `command/command` | Message thể hiện ý định thay đổi state | Chứa Spring/JPA entity hoặc logic I/O |
| `command/aggregate` | Xử lý command, kiểm tra invariant, apply event, rebuild state bằng event sourcing handler | Gọi REST, Kafka, Mongo hoặc repository |
| `command/event` | Fact bất biến đã xảy ra trong domain | Bị sửa breaking sau khi đã persist |
| `command/data` | Outbox hoặc write-side persistence phụ trợ | Trở thành read API cho client |
| `query/controller` | Nhận HTTP read request và gọi `QueryGateway` | Ghi dữ liệu nghiệp vụ |
| `query/queries` | Message mô tả dữ liệu cần đọc | Chứa mutation |
| `query/projection` | Consume domain event để cập nhật read model; xử lý query | Thay đổi Aggregate |
| `query/data` | Mongo document/repository và checkpoint cần thiết | Được coi là source-of-truth |
| `saga` | Điều phối workflow dài và compensation | Chứa logic thanh toán/tồn kho thuộc service khác |

### Luồng command

```mermaid
sequenceDiagram
    actor Admin
    participant C as CommandController
    participant G as CommandGateway
    participant A as Aggregate
    participant E as PostgreSQL Event Store
    participant P as Projection Handler
    participant M as MongoDB Read Model

    Admin->>C: POST/PUT request
    C->>G: sendAndWait(Command)
    G->>A: @CommandHandler
    A->>A: validate invariant + apply(Event)
    A->>E: append event in transaction
    E-->>P: tracked event
    P->>M: idempotent upsert
    G-->>C: command result/aggregate id
    C-->>Admin: 201/202 response
```

Response thành công của command không có nghĩa Mongo đã cập nhật ngay. Client đọc projection có thể thấy độ trễ ngắn; API cần trả aggregate ID/version để client retry/poll hợp lý.

### Luồng query

```mermaid
sequenceDiagram
    actor Customer
    participant C as QueryController
    participant G as QueryGateway
    participant H as QueryHandler
    participant M as MongoDB

    Customer->>C: GET request
    C->>G: query(Query, responseType)
    G->>H: @QueryHandler
    H->>M: read denormalized document
    M-->>H: document/page
    H-->>G: read DTO
    G-->>C: result
    C-->>Customer: 200 JSON
```

### Axon và Kafka

- Axon Command Bus/Query Bus/Event Bus chạy **bên trong** Catalog hoặc Order.
- PostgreSQL là Axon event store; MongoDB là projection có thể rebuild.
- Kafka chỉ mang integration event qua ranh giới microservice.
- Domain event và integration event không mặc định là cùng một class/contract.
- Subscribing outbox handler ghi outbox trong cùng JPA Unit of Work với event store; relay publish Kafka sau commit. Aggregate không publish Kafka.
- Tracking projection handler đọc lại event store để upsert Mongo và dùng token store để resume sau restart; không tạo distributed transaction PostgreSQL–MongoDB.
- Không có Axon Server trong Docker Compose, K3s hoặc Jenkins.

## 3. Template MVC/service-layer

```text
src/main/java/com/example/eshop/<context>/
├── controller/
├── service/
├── domain/
├── repository/
├── dto/
├── event/
└── config/
```

### Luồng request

```mermaid
flowchart LR
    HTTP[HTTP request] --> C[Controller]
    C --> S[Service / use case]
    S --> D[Domain entity/rules]
    S --> R[Repository]
    R --> DB[(PostgreSQL or Redis)]
    S --> O[Outbox when integration event is needed]
    S --> C
    C --> RESP[HTTP response DTO]
```

- `controller`: HTTP concerns, Bean Validation, principal/role và mapping status code.
- `service`: use case, orchestration nội bộ và `@Transactional` boundary.
- `domain`: entity/value object/rule; không phụ thuộc controller.
- `repository`: persistence access qua Spring Data/parameter binding; không ghép SQL từ input.
- `dto`: tách API contract khỏi entity.
- `event`: outbox/integration contract khi cần giao tiếp async.

## 4. Quy tắc transaction và consistency

- Một HTTP request không mở transaction xuyên nhiều service.
- Service MVC commit state + outbox trong một PostgreSQL transaction.
- Service CQRS commit event vào event store bằng Axon Unit of Work; side effect ngoài service đi qua outbox/processor idempotent.
- Consumer dùng inbox/event ID để chống duplicate.
- Query projection chấp nhận eventual consistency và phải rebuild được.
- Saga chỉ điều phối; Inventory và Payment vẫn tự bảo vệ transaction/invariant của chúng.

## 5. Gate trước khi implement service kế tiếp

1. Cây package đúng với loại service trong bảng phân loại.
2. Test chứng minh luồng chính và business rejection.
3. Mutation có transaction/idempotency phù hợp.
4. API/event contract được version và có test serialization.
5. Không có dependency Axon trong service MVC.
6. Với service CQRS: test persist/replay Aggregate, resume projection sau restart và verify không kết nối Axon Server.
7. Giải thích code theo từng tầng và data flow cho chủ project trước khi commit.
