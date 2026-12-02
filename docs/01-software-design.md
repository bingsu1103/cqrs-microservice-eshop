# Software design plan

## 1. Kiến trúc logic

```mermaid
flowchart TB
    U[Browser] -->|HTTPS| W[Next.js Storefront + BFF]
    A[Admin Browser] -->|HTTPS| W
    W -->|OIDC Authorization Code + PKCE| KC[Keycloak]
    W -->|REST, access token server-side| GW[Spring Cloud Gateway]

    GW --> CAT[Catalog Service]
    GW --> CART[Cart Service]
    GW --> INV[Inventory Service]
    GW --> ORD[Order Service]
    GW --> PAY[Payment Service]
    GW -.->|Tìm instance theo service ID| EUREKA[Eureka registry]

    CAT --> CPG[(Catalog PostgreSQL<br/>Axon Event Store)]
    CAT --> CM[(Catalog Mongo read model)]
    CART --> REDIS[(Redis)]
    INV --> IPG[(Inventory PostgreSQL)]
    ORD --> OPG[(Order PostgreSQL<br/>Axon Event + Saga Store)]
    ORD --> OM[(Order Mongo read model)]
    PAY --> PPG[(Payment PostgreSQL)]
    CAT --> S3[(S3 / MinIO dev)]

    CAT --> KAFKA[(Kafka)]
    INV --> KAFKA
    ORD --> KAFKA
    PAY --> KAFKA
    KAFKA --> NOTI[Notification Service]
    NOTI --> EMAIL[Email provider]
    PAY --> PSP[Payment provider sandbox]
```

### Ranh giới cần giữ

- Browser chỉ gọi Next.js/BFF. BFF giữ OIDC tokens ở server session; cookie trình duyệt chỉ là session identifier.
- Gateway xác thực JWT, rate limit và route; mỗi service vẫn xác thực JWT và authorization theo role/ownership (defense in depth).
- Profile `eureka` dùng Spring Cloud Netflix để đăng ký và tra cứu các instance HTTP. Xem [cách chạy local](../README.md#chạy-local).
- Trong Catalog/Order, command và query nội bộ đi qua Axon Gateway chạy embedded. Kafka chỉ truyền integration event giữa bounded contexts, không route Axon command xuyên service.
- Notification không tham gia transaction đặt hàng; lỗi gửi email không làm rollback đơn.

## 2. Bounded context và trách nhiệm service

| Service | Trách nhiệm | Data owner | Không chịu trách nhiệm |
|---|---|---|---|
| `storefront-web` | UI, SSR, BFF session, CSRF boundary | session Redis (nếu scale >1 replica) | business rules, password |
| `api-gateway` | routing, auth coarse-grained, rate limit, correlation ID | không có business DB | orchestration checkout |
| Keycloak | identity, credential, MFA tùy chọn, realm roles | Keycloak PostgreSQL | customer/order profile nghiệp vụ |
| `catalog-service` | product, category, brand, SKU, price, media metadata; catalog query | PostgreSQL + Mongo projection | inventory quantity |
| `inventory-service` | on-hand, reservation, release, confirm deduction, stock ledger | PostgreSQL | product description/price |
| `cart-service` | active cart và cart item snapshot ngắn hạn | Redis | authoritative price/stock |
| `order-service` | checkout, order aggregate, price snapshot, state machine, Saga orchestration | PostgreSQL + Mongo projection | charge/refund implementation |
| `payment-service` | payment intent, provider adapter, webhook, refund, idempotency | PostgreSQL | order lifecycle |
| `notification-service` | template và gửi email từ event | PostgreSQL nhỏ hoặc Mongo | quyết định nghiệp vụ |

Không tách Customer Service ở MVP. Keycloak lưu identity; địa chỉ checkout được snapshot vào order. Khi cần address book/loyalty mới thêm `customer-service`.

## 3. Đặc tả nghiệp vụ

### 3.1 Catalog

- Product là mẫu hàng; SKU là biến thể bán được, ví dụ màu/layout/kích thước.
- SKU code là duy nhất và bất biến sau khi có order.
- Giá là số nguyên `price_amount` theo VND, không dùng `double`.
- Thuộc tính linh hoạt nằm trong payload domain event ở PostgreSQL event store và document Mongo ở read model.
- Chỉ sản phẩm `ACTIVE` được public; xoá logic bằng `status`, không hard-delete sản phẩm đã bán.
- Ảnh được upload bằng pre-signed URL; client không truyền file lớn xuyên Spring service.

### 3.2 Inventory

- `available = on_hand - reserved` và không bao giờ âm.
- Reserve theo `orderId`, có TTL nghiệp vụ; command lặp lại cùng `orderId + skuId` trả cùng kết quả.
- Payment thành công thì confirm reservation; order hủy/timeout thì release.
- Mọi thay đổi stock sinh immutable ledger entry để audit.
- Dùng `@Version` optimistic locking hoặc atomic conditional update; retry conflict có giới hạn.

### 3.3 Cart

- Một active cart cho mỗi user; anonymous cart là phase sau.
- Cart giữ `skuId`, quantity và display snapshot, nhưng checkout luôn lấy lại authoritative price/status.
- TTL gợi ý 30 ngày; cart không reserve stock.
- Quantity bị giới hạn theo business rule, ví dụ 1–10 mỗi SKU.

### 3.4 Order

- Client gửi `Idempotency-Key` khi checkout; cùng user + key không tạo hai đơn.
- Order lưu snapshot tên SKU, đơn giá, quantity, discount, địa chỉ và tổng tiền.
- State tối thiểu: `PENDING`, `STOCK_RESERVED`, `PAYMENT_PENDING`, `PAID`, `CONFIRMED`, `CANCELLING`, `CANCELLED`, `PAYMENT_FAILED`.
- Chỉ server tính tổng tiền. Mọi giá/tổng từ client chỉ phục vụ hiển thị và phải bị bỏ qua.
- Sau `CONFIRMED`, thay đổi catalog không ảnh hưởng order history.

### 3.5 Payment

- MVP tích hợp trực tiếp Braintree Sandbox qua adapter `PaymentGateway`; Hosted Fields tokenize
  thẻ ở browser và backend chỉ nhận nonce. Unit test mock port, không dùng fake provider runtime.
- VNPay được giữ làm adapter tùy chọn qua `PAYMENT_PROVIDER=VNPAY`, không phải mặc định demo.
- Không lưu PAN/CVV. Chỉ lưu provider reference, status, amount và metadata không nhạy cảm.
- Webhook phải verify signature, chống replay và idempotent theo provider event ID.
- Redirect success từ browser không phải bằng chứng thanh toán; webhook hoặc server-to-server verification mới quyết định.
- Refund cũng là state machine/idempotent operation.

### 3.6 Notification

- Consume `OrderConfirmed`, `PaymentSucceeded`, `OrderCancelled` từ Kafka.
- Inbox/dedup theo `eventId`; retry exponential backoff; hết retry chuyển DLT.
- Template có version; không log email body chứa PII ở mức info.

## 4. API hiện thực

Prefix `/api/v1`; dùng OpenAPI 3.1, Problem Details (`application/problem+json`) và UTC ISO-8601.

### Public/customer

| Method | Endpoint | Ghi chú |
|---|---|---|
| `GET` | `/catalog/products` | filter, sort, cursor/page |
| `GET` | `/catalog/products/{productId}` | Mongo read model theo ID |
| `GET` | `/catalog/products/by-slug/{slug}` | Mongo read model theo slug |
| `GET` | `/catalog/brands`, `/catalog/categories` | taxonomy active |
| `GET` | `/catalog/brands/{slug}`, `/catalog/categories/{slug}` | taxonomy theo slug |
| `GET` | `/inventory/skus/{skuId}/availability` | số lượng có thể làm mờ nếu cần |
| `GET/DELETE` | `/cart` | đọc hoặc xóa cart của principal hiện tại |
| `POST` | `/cart/items` | validate quantity |
| `PUT/DELETE` | `/cart/items/{skuId}` | cập nhật/xóa |
| `POST` | `/cart/validate` | revalidate trước checkout |
| `POST` | `/orders` | bắt buộc `Idempotency-Key` |
| `GET` | `/orders` | chỉ owner hoặc admin |
| `GET` | `/orders/{orderId}` | order projection |
| `POST` | `/orders/{orderId}/cancel` | command idempotent |
| `GET` | `/payments/braintree/{providerReference}/client-token` | checkout detail và sandbox client token; yêu cầu JWT |
| `POST` | `/payments/braintree/{providerReference}/checkout` | nhận Hosted Fields nonce; yêu cầu JWT |
| `GET` | `/payments/vnpay/ipn` | server-to-server callback; public nhưng xác minh checksum |

### Admin

- Catalog: `/admin/products`, `/admin/products/{productId}/media`, `/admin/brands`,
  `/admin/categories`, `/admin/catalog/products`, `/admin/catalog/projections/rebuild`;
- Inventory: `/admin/inventory/adjustments`, `/admin/inventory/skus/{skuId}/ledger`;
- Order: `/admin/orders/{orderId}/force-cancel`, `/admin/orders/projections/rebuild`;
- Payment: `/admin/payments/{paymentId}/refunds`,
  `/admin/payments/{paymentId}/provider-query`.

Admin endpoints được Gateway và từng service kiểm tra theo role chuyên biệt
`CATALOG_MANAGER`, `INVENTORY_MANAGER`, `ORDER_MANAGER` hoặc `ESHOP_ADMIN`; write action ghi
audit actor, correlation ID, idempotency key và reason khi contract yêu cầu.

## 5. CQRS và consistency model

### Catalog CQRS

1. Admin gọi `CommandController`; controller tạo command và gọi `CommandGateway.sendAndWait(...)`.
2. Axon chuyển command đến `@CommandHandler` trong Aggregate.
3. Aggregate kiểm tra invariant rồi gọi `AggregateLifecycle.apply(domainEvent)`.
4. Event được append vào Axon JPA event store trong PostgreSQL; đây là write source-of-truth của aggregate.
5. Axon pooled streaming event processor đọc event đã lưu từ `eventStore`. `ProductProjection` và `TaxonomyProjection` cập nhật các collection `product_views` và `taxonomy_views`. Axon lưu vị trí xử lý vào `token_entry` trên PostgreSQL.
6. Query API tạo query và gọi `QueryGateway`; `@QueryHandler` đọc MongoDB.
7. Với event cần phát sang service khác, subscribing outbox handler ghi integration outbox trong cùng JPA Unit of Work với event store; relay chỉ publish Kafka sau commit.

Mongo document có thể chứa product + brand + category names + SKUs + price range + selected availability. Availability là hint; checkout luôn kiểm tra Inventory.

### Order CQRS

- Command side: Order Aggregate được phục hồi từ Axon event store; Saga/token state lưu PostgreSQL.
- Query side: `order_views` trong Mongo, tối ưu lịch sử đơn và admin view.
- `CommandGateway`, `QueryGateway`, Aggregate, Event Handler và Projection theo cùng convention của Catalog.
- Axon Saga điều phối workflow Order–Inventory–Payment; Kafka/outbox là kênh giao tiếp giữa các microservice.
- Integration events vẫn được publish qua transactional outbox/Kafka. Không để event handler publish Kafka trực tiếp trước khi local transaction commit.

Ví dụ, `ProductUpdatedEvent` đã commit trong PostgreSQL được `ProductProjection` đọc
và áp dụng lên document sản phẩm ở MongoDB. Handler dùng số thứ tự event để bỏ qua
bản cập nhật đã áp dụng. API đọc MongoDB có thể trả dữ liệu cũ trong khoảng thời gian
giữa lúc command thành công và lúc projection cập nhật. Dữ liệu đọc được dựng từ
domain events do ứng dụng ghi vào Event Store.

### Phân loại service và convention bắt buộc

| Nhóm | Service | Convention |
|---|---|---|
| CQRS + Event Sourcing | `catalog-service`, `order-service` | `command/` + `query/`, Axon Framework 4 embedded, PostgreSQL event/Saga store, MongoDB projection |
| MVC/service-layer | `inventory-service`, `cart-service`, `payment-service`, `notification-service` | `controller/` + `service/` + `domain/` + `repository/`; không Axon |
| Edge | `api-gateway`, `storefront-web` | Gateway/BFF theo trách nhiệm riêng, không áp template domain service |

### Rebuild projection

- Projector lưu checkpoint/event version.
- Có admin job `rebuild-catalog-projection` và `rebuild-order-projection` chạy vào collection mới.
- Sau khi bắt kịp, đổi alias/logical collection; không drop collection đang phục vụ trước khi verify.

## 6. Order–Payment Saga

Chọn orchestration Saga trong `order-service` vì luồng có business state rõ và dễ quan sát hơn choreography thuần.

```mermaid
sequenceDiagram
    actor C as Customer
    participant O as Order Service / Axon Saga
    participant I as Inventory Service
    participant P as Payment Service
    participant K as Kafka
    participant N as Notification

    C->>O: CreateOrder(idempotencyKey)
    O->>O: TX save PENDING + outbox
    O->>I: ReserveStock(orderId, items)
    alt stock available
        I->>I: TX reservation + ledger
        I-->>O: StockReserved
        O->>P: CreatePayment(orderId, amount)
        alt payment succeeds
            P->>P: TX payment SUCCEEDED + outbox
            P-->>O: PaymentSucceeded
            O->>I: ConfirmReservation(orderId)
            I-->>O: StockCommitted
            O->>O: TX order CONFIRMED + outbox
            O->>K: OrderConfirmed
            K-->>N: send confirmation
        else payment fails or times out
            P-->>O: PaymentFailed
            O->>I: ReleaseReservation(orderId)
            O->>O: TX order PAYMENT_FAILED/CANCELLED
        end
    else insufficient stock
        I-->>O: StockRejected
        O->>O: TX order CANCELLED
    end
```

### Compensation và corner cases

| Failure | Hành động |
|---|---|
| Reserve stock thất bại | Cancel order; không tạo payment |
| Tạo payment thất bại | Release stock; mark payment failed |
| Payment success nhưng confirm stock timeout | Retry idempotently; alert; không tự refund ngay khi chưa xác định trạng thái |
| Stock reservation thực sự mất sau payment | Refund payment, cancel order, tạo incident |
| Duplicate message/webhook | Inbox/idempotency trả lại kết quả đã xử lý |
| Saga quá hạn | Scheduled timeout command; query trạng thái trước compensation |

Mỗi participant lưu operation result theo `orderId + operationType`. Retry chỉ áp dụng lỗi transient với backoff/jitter; business rejection không retry.

## 7. Transaction và an toàn dữ liệu

- Service MVC đặt `@Transactional` tại service mutation; controller không điều khiển transaction. Service CQRS dùng Axon Unit of Work/transaction manager cho command và event store.
- Isolation mặc định `READ_COMMITTED`; dùng row lock/optimistic version ở điểm tranh chấp thay vì nâng isolation toàn hệ thống.
- `@Version` cho Product, SKU, InventoryItem, Order và Payment.
- Unique constraints cho SKU code, order number, checkout idempotency key, provider payment/event ID.
- Transactional outbox cùng database transaction với aggregate mutation.
- Consumer dùng inbox table/unique event ID; xử lý theo at-least-once.
- Flyway migration forward-only; destructive migration theo expand–migrate–contract.
- ORM không tự động loại mọi SQL injection: cấm nối chuỗi input vào JPQL/native SQL; sort/filter dùng allowlist và bind parameters.

## 8. Security design

### 8.1 OIDC/BFF và cookie

- Next.js dùng Authorization Code + PKCE với confidential BFF client.
- Access/refresh token chỉ nằm server-side, mã hóa at rest nếu lưu session Redis; tuyệt đối không lưu browser storage.
- Cookie production: `HttpOnly; Secure; SameSite=Lax; Path=/`; tên dùng prefix `__Host-` khi không cần `Domain`.
- Session ID rotate sau login/privilege change; idle timeout và absolute timeout; logout revoke Keycloak session.
- Nếu luồng cross-site thực sự bắt buộc `SameSite=None`, bắt buộc `Secure` và thêm CSRF token/origin validation.

### 8.2 CSRF, CORS và headers

- BFF dùng cookie auth nên mọi unsafe method cần CSRF protection: synchronizer token/double-submit + kiểm tra `Origin`/`Sec-Fetch-Site`.
- CORS production là allowlist chính xác (`https://shop.example.com`, `https://admin.example.com`), không dùng `*` với credentials.
- Chỉ cho phép methods/headers cần thiết; preflight cache có giới hạn; dev origin nằm config riêng.
- Security headers tại edge/BFF: HSTS, CSP có nonce, `frame-ancestors 'none'`, `X-Content-Type-Options: nosniff`, Referrer-Policy, Permissions-Policy.
- Gateway/service không tin `X-User-*` từ internet; identity lấy từ JWT đã verify.

### 8.3 Authorization và validation

- Roles ban đầu: `customer`, `catalog-manager`, `inventory-manager`, `order-manager`, `eshop-admin`.
- Role chỉ là coarse-grained; order endpoint luôn check `subject == order.customerId` hoặc admin.
- Bean Validation ở request DTO; giới hạn length/quantity; reject unknown critical enum/value.
- Upload dùng MIME allowlist, magic-byte validation, size limit, random object key; bucket private, signed URL ngắn hạn.
- Rate limit theo IP cho public query và theo subject cho mutation/login-sensitive paths.

### 8.4 Secrets, logs và supply chain

- Không commit secret; local `.env.example` chỉ chứa placeholder. Cluster dùng SOPS + age hoặc External Secrets.
- Mask Authorization, Cookie, password, payment secret, address và email; production log structured JSON.
- Audit admin changes append-only; retention rõ ràng.
- CI chạy SAST, dependency scan, secret scan, SBOM và container scan; pin base image bằng digest ở release.
- mTLS STRICT trong mesh, NetworkPolicy default deny và egress allowlist.

## 9. Database design tối giản

Mỗi service có database riêng về mặt ownership. Ở local có thể dùng một PostgreSQL instance với database/schema tách biệt; production có thể cùng cluster Postgres nhưng credential riêng.

### Catalog PostgreSQL

```text
domain_event_entry(global_index, event_identifier, type, aggregate_identifier,
                   sequence_number, payload_type, payload_revision,
                   payload, metadata, time_stamp)
snapshot_event_entry(event_identifier, type, aggregate_identifier,
                     sequence_number, payload_type, payload_revision,
                     payload, metadata, time_stamp)
token_entry(processor_name, segment, token, token_type, timestamp, owner)
catalog_unique_keys(key_type, normalized_value, aggregate_id, created_at)
outbox_events(id, aggregate_type, aggregate_id, event_type,
              event_version, payload_jsonb, occurred_at, published_at?)
```

Tên cột/bảng Axon chính xác được lấy từ schema/version thư viện đã pin, không tự đoán migration production. `catalog_unique_keys` dùng unique constraint cho slug/SKU để bảo vệ invariant xuyên Aggregate; event store là source-of-truth của Product/Brand/Category. Payload event có thể dùng serializer JSON trong DB để dễ debug, nhưng code không query payload event như read model.

### Catalog Mongo read model

```json
{
  "_id": "product-id",
  "slug": "mechanical-keyboard-x",
  "name": "Mechanical Keyboard X",
  "brand": { "id": "...", "name": "..." },
  "category": { "id": "...", "name": "Keyboard" },
  "attributes": { "switch": "brown", "layout": "TKL" },
  "skus": [{ "id": "...", "code": "KB-X-BR", "price": 1990000 }],
  "priceRange": { "min": 1990000, "max": 2190000, "currency": "VND" },
  "media": [],
  "status": "ACTIVE",
  "projectionVersion": 12,
  "updatedAt": "..."
}
```

Indexes: unique `slug`; compound category/status/price; brand/status; selected `attributes.*`. Không index mọi dynamic field.

### Inventory PostgreSQL

```text
inventory_items(sku_id, on_hand, reserved, version, updated_at)
reservations(id, order_id, sku_id, quantity, status, expires_at, created_at)
stock_ledger(id, sku_id, delta_on_hand, delta_reserved, reason,
             reference_type, reference_id, actor_id?, created_at)
inbox_events(event_id, event_type, processed_at)
outbox_events(...)
```

Unique `(order_id, sku_id)` cho reservation.

### Order PostgreSQL

```text
domain_event_entry(...)
snapshot_event_entry(...)
token_entry(...)
saga_entry(saga_id, revision, saga_type, serialized_saga)
association_value_entry(id, association_key, association_value,
                        saga_id, saga_type)
order_idempotency_keys(customer_id, idempotency_key, order_id, created_at)
inbox_events(...)
outbox_events(...)
```

Unique `(customer_id, idempotency_key)` và order number lookup. Order detail/history phục vụ API nằm trong Mongo projection; lịch sử domain gốc nằm trong event store. Tên bảng Saga/token thực tế tiếp tục được khóa bằng migration sau compatibility spike.

### Payment PostgreSQL

```text
payments(id, order_id, provider, provider_txn_ref, provider_payment_id?, amount,
         currency, status, payment_url, idempotency_key, version, created_at, updated_at)
payment_attempts(id, payment_id, provider_event_id?, status,
                 failure_code?, safe_metadata_jsonb, created_at)
refunds(id, payment_id, provider_refund_id?, amount, status,
        idempotency_key, created_at, updated_at)
webhook_inbox(provider, provider_event_id, payload_hash, processed_at)
outbox_events(...)
```

## 10. Event contract

Envelope chuẩn:

```json
{
  "eventId": "uuid",
  "eventType": "payment.succeeded",
  "eventVersion": 1,
  "aggregateId": "uuid",
  "occurredAt": "2026-11-04T10:00:00Z",
  "producer": "payment-service",
  "correlationId": "uuid",
  "causationId": "uuid",
  "data": {}
}
```

Topic đề xuất theo domain, không theo consumer: `eshop.catalog.events.v1`, `eshop.inventory.events.v1`, `eshop.order.events.v1`, `eshop.payment.events.v1`. DLT tương ứng `.dlt`. Partition key là aggregate/order ID để giữ thứ tự trong một aggregate.

Event schema phải backward-compatible; consumer bỏ qua field lạ. Breaking change tạo version mới, không âm thầm đổi semantics.

## 11. Third-party và stack bổ sung

| Nhu cầu | Đề xuất | Local/test |
|---|---|---|
| Payment | Adapter cho Stripe test mode hoặc cổng nội địa sandbox | WireMock + fake adapter |
| Email | AWS SES nếu đã verify; nếu không Resend/SendGrid free allowance | Mailpit |
| Object storage | AWS S3 | MinIO |
| API docs | springdoc-openapi | Swagger UI chỉ bật dev/admin |
| Contract test | Pact hoặc Spring Cloud Contract | Testcontainers |
| DB migration | Flyway | chạy khi startup dev, job riêng prod |
| CQRS/Event Sourcing | Axon Framework 4 embedded | JPA event/token/Saga store trên PostgreSQL; không Axon Server |
| Mapping | MapStruct | compile-time |
| Testing | JUnit 5, Mockito, AssertJ, Testcontainers, Playwright | Docker required |
| Quality | JaCoCo, SonarQube Community, SpotBugs, Checkstyle | Jenkins gate |
| Resilience | Resilience4j | fault injection integration test |
| Observability | Micrometer, OpenTelemetry Collector | Prometheus/Tempo/Loki |

Không thêm service discovery như Eureka trong Kubernetes; Kubernetes DNS đã đảm nhiệm. Không thêm Elasticsearch cho đến khi Mongo search không đáp ứng yêu cầu đo được.

## 12. Cây thư mục monorepo

```text
cqrs-microservice-eshop/
├── README.md
├── docs/
│   ├── adr/
│   ├── api/
│   ├── diagrams/
│   └── runbooks/
├── apps/
│   ├── storefront-web/              # Next.js App Router + BFF
│   └── api-gateway/                 # Spring Cloud Gateway
├── services/
│   ├── catalog-service/
│   ├── inventory-service/
│   ├── cart-service/
│   ├── order-service/
│   ├── payment-service/
│   └── notification-service/
├── libs/
│   ├── java-observability-starter/  # technical only, no domain model
│   ├── java-security-starter/
│   └── event-envelope/
├── contracts/
│   ├── openapi/
│   ├── events/
│   └── pact/
├── platform/
│   ├── compose/                     # local dependencies
│   ├── docker/
│   ├── helm/
│   ├── gitops/
│   ├── terraform/
│   └── jenkins/
├── tests/
│   ├── e2e/
│   ├── performance/
│   └── smoke/
├── scripts/
├── .github/                         # templates/renovate only; Jenkins is CI
├── pom.xml                          # Maven aggregator/BOM
└── package.json                     # frontend workspace commands
```

Service dùng CQRS bám sát cấu trúc của `microservice-hoc`:

```text
src/main/java/com/example/eshop/catalog/
├── command/
│   ├── aggregate/       # @Aggregate, @CommandHandler, @EventSourcingHandler
│   ├── command/         # immutable command DTO
│   ├── controller/      # REST write endpoints -> CommandGateway
│   ├── data/            # write-side/outbox persistence cần thiết
│   ├── event/           # immutable domain events
│   └── model/           # command request/response model
├── query/
│   ├── controller/      # REST read endpoints -> QueryGateway
│   ├── data/            # Mongo document/repository
│   ├── model/           # read DTO/document model
│   ├── projection/      # @EventHandler + @QueryHandler
│   └── queries/         # immutable query messages
├── config/              # Axon/JPA/Mongo/security config
└── shared/              # event envelope/error primitives nội bộ
```

`order-service` dùng cùng cây trên và thêm `saga/` cho Axon Saga, deadline và association mapping.

Service MVC/service-layer dùng cấu trúc đơn giản:

```text
src/main/java/com/example/eshop/inventory/
├── controller/          # REST endpoint, validation, HTTP mapping
├── service/             # use case + @Transactional boundary
├── domain/              # entity, value object, business rule
├── repository/          # Spring Data repository
├── dto/                 # request/response; không expose entity trực tiếp
├── event/               # outbox/integration event nếu service cần
└── config/              # security, persistence, messaging
```

Mục tiêu là nhìn cây thư mục biết ngay service thuộc loại nào. Không ép service đơn giản phải có ports/adapters; không tạo shared domain entity/DTO giữa services. Chỉ chia sẻ contract đã version, không chia sẻ database model.

## 13. Chiến lược kiểm thử phần mềm

- Unit: domain rules, mapper, state transition; nhanh và không Spring context khi không cần.
- Slice: controller security, JPA repository, Mongo repository, Kafka serialization.
- Integration: Testcontainers cho PostgreSQL/MongoDB/Kafka/Redis; verify outbox và idempotency.
- Contract: consumer/provider contracts cho REST và event schema compatibility.
- Saga: ma trận happy path, reserve reject, payment reject, timeout, duplicate, out-of-order và compensation failure.
- E2E: Playwright từ login đến order confirmed trên local compose.
- Security: unauthorized/forbidden ownership, CSRF, CORS, cookie flags, webhook signature, mass assignment.
- Performance baseline: catalog query, checkout và Kafka lag; chưa cần benchmark quy mô giả tạo.

## 14. Chiến lược Axon đã chốt

Catalog và Order dùng Axon Framework 4 embedded. Axon Server bị loại khỏi local, CI và production deployment; PostgreSQL cung cấp JPA event store/token store/Saga store. Kafka/outbox vẫn là ranh giới integration giữa các service. Xem [ADR-001](adr/ADR-001-axon-production-strategy.md).

Trước khi khóa dependency, thực hiện compatibility spike giữa Spring Boot version đang dùng và Axon Framework 4.x được chọn. Gate của spike: application context khởi động, command/event được persist, aggregate replay được, projection token resume sau restart và không có kết nối Axon Server.
