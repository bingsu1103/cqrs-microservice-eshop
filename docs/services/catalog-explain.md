# Catalog Service — giải thích kiến trúc và luồng dữ liệu

Catalog Service là service CQRS + Event Sourcing quản lý Product, SKU, Brand,
Category và media. Product không được lưu như một JPA entity thông thường. Trạng
thái ghi được hình thành từ chuỗi event trong PostgreSQL, còn MongoDB giữ read
model để phục vụ truy vấn.

## 1. Kiến trúc tổng thể

```mermaid
flowchart LR
    Client[Next.js / Admin Client]

    subgraph Catalog Service
        Security[Spring Security + Keycloak JWT]

        subgraph Command Side
            CC[Command Controller]
            CG[Axon CommandGateway]
            INT[Uniqueness + Taxonomy Interceptor]
            AGG[Product / Taxonomy Aggregate]
            CEH[Command-side Event Handler]
        end

        subgraph Query Side
            QC[Query Controller]
            QG[Axon QueryGateway]
            PROJ[Product / Taxonomy Projection]
            REBUILD[Shadow Projection Rebuild]
        end

        RELAY[Outbox Relay]
        MEDIA[S3 Presigner]
    end

    PG[(PostgreSQL\nEvent Store + Outbox)]
    MG[(MongoDB\nRead Models)]
    KF[(Kafka)]
    S3[(MinIO / AWS S3)]

    Client --> Security
    Security --> CC
    Security --> QC

    CC --> CG --> INT --> AGG
    AGG -->|Domain Event| PG
    AGG --> CEH
    CEH -->|same transaction| PG

    PG -->|Pooled event processor| PROJ
    PROJ --> MG

    QC --> QG --> PROJ
    PROJ --> MG

    PG --> RELAY --> KF
    CC --> MEDIA --> S3
    REBUILD --> PG
    REBUILD --> MG
```

Có ba luồng tách biệt:

1. **Command:** ghi thay đổi vào PostgreSQL Event Store.
2. **Projection:** đọc domain event từ PostgreSQL rồi cập nhật MongoDB.
3. **Integration:** đọc transactional outbox rồi publish sang Kafka.

Kafka không được dùng để đồng bộ PostgreSQL sang MongoDB. MongoDB được đồng bộ
bởi Axon event processor đọc Event Store.

## 2. Các phân hệ

### 2.1. Product command side

Chức năng:

- tạo Product;
- cập nhật Product;
- đổi trạng thái Product;
- thiết lập danh sách media;
- kiểm tra Brand và Category hợp lệ;
- bảo đảm slug và SKU duy nhất.

Business rules:

- Product mới luôn ở trạng thái `DRAFT`;
- Product phải có ít nhất một SKU;
- Brand và Category phải tồn tại và đang `ACTIVE`;
- Product slug là duy nhất;
- SKU code là duy nhất trên toàn Catalog;
- SKU code không được đổi sau khi SKU đã tồn tại;
- Product `ARCHIVED` không được cập nhật;
- một Product có tối đa 10 media;
- media phải nằm dưới prefix `catalog/products/{productId}/`;
- object key và `sortOrder` media không được trùng.

Trạng thái hợp lệ:

```text
DRAFT ──> ACTIVE ──> ARCHIVED
   └────────────────> ARCHIVED
```

`ARCHIVED` là trạng thái cuối.

### 2.2. Brand và Category

Brand và Category dùng chung `TaxonomyAggregate`, phân biệt bởi:

```java
TaxonomyType.BRAND
TaxonomyType.CATEGORY
```

Quy tắc:

- tạo mới ở trạng thái `DRAFT`;
- slug Brand duy nhất trong nhóm Brand;
- slug Category duy nhất trong nhóm Category;
- slug không được cập nhật, chỉ tên được cập nhật;
- taxonomy `ARCHIVED` không được sửa;
- không thể dùng Category ID ở vị trí Brand hoặc ngược lại;
- Product chỉ sử dụng taxonomy đang `ACTIVE`.

### 2.3. Query và MongoDB projection

MongoDB chứa hai collection:

- `product_views`;
- `taxonomy_views`.

Public API chỉ trả dữ liệu `ACTIVE`. Admin API có thể đọc mọi trạng thái.

### 2.4. Transactional outbox và Kafka

Các integration event hiện có:

- `catalog.product.created.v1`;
- `catalog.product.updated.v1`;
- `catalog.product.status-changed.v1`;
- `catalog.product.media-set.v1`;
- `catalog.taxonomy.created.v1`;
- `catalog.taxonomy.updated.v1`;
- `catalog.taxonomy.status-changed.v1`.

Integration event được ghi vào `catalog_outbox` trong cùng transaction với domain
event. `CatalogOutboxRelay` chạy định kỳ:

1. lấy tối đa 50 event `PENDING`;
2. khóa row bằng `PESSIMISTIC_WRITE`;
3. publish Kafka với key là aggregate ID;
4. thành công thì đổi trạng thái thành `PUBLISHED`;
5. thất bại thì retry theo exponential backoff;
6. sau 10 lần thất bại thì đổi trạng thái thành `DEAD`.

Đây là cơ chế **at-least-once delivery**, do đó consumer phải idempotent.

### 2.5. Media và S3

Media sử dụng ba bước:

1. backend tạo presigned PUT URL;
2. frontend upload file trực tiếp lên MinIO hoặc AWS S3;
3. frontend gọi Catalog để lưu metadata media vào event stream.

Giới hạn:

- `image/jpeg`;
- `image/png`;
- `image/webp`;
- tối đa 10 MiB;
- URL hết hạn sau 10 phút.

Khi lưu metadata, Catalog kiểm tra object key có thuộc Product hay không. Hiện
tại Catalog chưa gọi S3 `HEAD` lần nữa để xác minh object đã thực sự được upload.

### 2.6. Projection rebuild

Endpoint admin có thể xây lại MongoDB từ Event Store:

1. khóa để ngăn hai rebuild chạy đồng thời;
2. dừng Product và Taxonomy processors;
3. replay event từ PostgreSQL;
4. tạo shadow collections;
5. tạo index trên shadow collections;
6. rename live collection thành backup;
7. rename shadow thành live;
8. rollback collection cũ nếu xảy ra lỗi;
9. xóa backup sau khi swap thành công;
10. khởi động lại processors.

## 3. Domain object và persistence entity

### 3.1. Aggregate

#### `ProductAggregate`

Trạng thái được phục hồi từ event:

- `productId`;
- `name`;
- `slug`;
- `description`;
- `brandId`;
- `categoryId`;
- `attributes`;
- `status`;
- `skus`;
- `media`.

`ProductAggregate` không có `@Entity` và không ánh xạ tới bảng `product`.

#### `TaxonomyAggregate`

Trạng thái cần thiết để kiểm tra business rule:

- `taxonomyId`;
- `type`;
- `status`.

Tên và slug không cần giữ trong aggregate sau khi tạo vì các giá trị này không
được dùng để kiểm tra invariant tương lai.

### 3.2. Value object

#### `ProductSku`

- `skuId`;
- `code`;
- `optionValues`;
- `priceAmount`;
- `currency`.

Tiền được lưu bằng integer `long`, ví dụ `2_490_000 VND`, để tránh lỗi làm tròn
của `double`.

#### `ProductMedia`

- `objectKey`;
- `altText`;
- `sortOrder`.

### 3.3. PostgreSQL JPA entities

#### `CatalogOutboxEvent`

Ánh xạ bảng `catalog_outbox`, lưu integration event chờ gửi Kafka.

#### `CatalogUniqueKey`

Ánh xạ bảng `catalog_unique_key`, giữ reservation cho:

- Product slug;
- SKU code;
- Brand slug;
- Category slug.

Column `product_id` hiện được dùng như owner aggregate ID, kể cả khi owner là
taxonomy. Tên chính xác hơn về mặt ý nghĩa sẽ là `aggregate_id`.

#### `CatalogTaxonomyState`

Ánh xạ bảng `catalog_taxonomy_state`, chỉ giữ:

- taxonomy ID;
- type;
- status.

Bảng này giúp command Product kiểm tra Brand/Category bằng dữ liệu command-side
transactionally consistent, thay vì đọc MongoDB eventual-consistent.

### 3.4. MongoDB documents

#### `ProductView`

Một document chứa:

- Product information;
- Brand/Category ID;
- attributes;
- toàn bộ SKU;
- toàn bộ media;
- `minPrice`, `maxPrice`;
- status;
- aggregate version;
- created/updated time.

#### `TaxonomyView`

- ID;
- type;
- name;
- slug;
- status;
- aggregate version;
- created/updated time.

## 4. API

### 4.1. Public API

Các endpoint này không yêu cầu JWT.

| Method | Endpoint | Chức năng |
|---|---|---|
| `GET` | `/api/v1/catalog/products` | Danh sách Product `ACTIVE` |
| `GET` | `/api/v1/catalog/products/{productId}` | Product `ACTIVE` theo ID |
| `GET` | `/api/v1/catalog/products/by-slug/{slug}` | Product `ACTIVE` theo slug |
| `GET` | `/api/v1/catalog/brands` | Danh sách Brand `ACTIVE` |
| `GET` | `/api/v1/catalog/brands/{slug}` | Brand theo slug |
| `GET` | `/api/v1/catalog/categories` | Danh sách Category `ACTIVE` |
| `GET` | `/api/v1/catalog/categories/{slug}` | Category theo slug |

Product list hỗ trợ các query parameter:

- `brandId`;
- `categoryId`;
- `minPrice`;
- `maxPrice`;
- `keyword`;
- `page`, mặc định `0`;
- `size`, mặc định `20`, tối đa `100`;
- `sort`.

Các giá trị sort:

- `UPDATED_DESC`;
- `PRICE_ASC`;
- `PRICE_DESC`;
- `NAME_ASC`.

Ví dụ:

```http
GET /api/v1/catalog/products?categoryId=...&minPrice=500000&maxPrice=3000000&page=0&size=20&sort=PRICE_ASC
```

Price filter kiểm tra khoảng giá SKU có giao với khoảng yêu cầu:

```text
product.maxPrice >= requested.minPrice
product.minPrice <= requested.maxPrice
```

### 4.2. Admin Product API

Yêu cầu realm role `CATALOG_MANAGER` hoặc `ESHOP_ADMIN`.

| Method | Endpoint | Chức năng |
|---|---|---|
| `POST` | `/api/v1/admin/products` | Tạo Product |
| `PUT` | `/api/v1/admin/products/{productId}` | Cập nhật Product |
| `PATCH` | `/api/v1/admin/products/{productId}/status` | Đổi trạng thái |
| `GET` | `/api/v1/admin/catalog/products` | Tìm Product mọi trạng thái |
| `GET` | `/api/v1/admin/catalog/products/{productId}` | Đọc chi tiết DRAFT/ACTIVE/ARCHIVED để edit và quản lý media |
| `POST` | `/api/v1/admin/products/{productId}/media/upload-url` | Tạo presigned URL |
| `PUT` | `/api/v1/admin/products/{productId}/media` | Lưu metadata media |

Ví dụ tạo Product:

```json
{
  "name": "Logitech MX Master 3S",
  "slug": "logitech-mx-master-3s",
  "description": "Wireless productivity mouse",
  "brandId": "uuid-brand",
  "categoryId": "uuid-category",
  "attributes": {
    "connection": "Bluetooth",
    "sensor": "8000 DPI"
  },
  "skus": [
    {
      "code": "MX3S-GRAPHITE",
      "optionValues": {
        "color": "Graphite"
      },
      "priceAmount": 2490000
    }
  ]
}
```

Server tự sinh `productId`, `skuId`, `occurredAt`, gán `currency = VND` và
`status = DRAFT`. Response là `201 Created`, có body:

```json
{
  "productId": "generated-uuid"
}
```

Header `Location` trỏ đến public Product endpoint.

Đổi trạng thái:

```json
{
  "status": "ACTIVE"
}
```

### 4.3. Admin Brand và Category API

| Method | Endpoint |
|---|---|
| `POST` | `/api/v1/admin/brands` |
| `PUT` | `/api/v1/admin/brands/{id}` |
| `PATCH` | `/api/v1/admin/brands/{id}/status` |
| `GET` | `/api/v1/admin/brands` |
| `POST` | `/api/v1/admin/categories` |
| `PUT` | `/api/v1/admin/categories/{id}` |
| `PATCH` | `/api/v1/admin/categories/{id}/status` |
| `GET` | `/api/v1/admin/categories` |

Tạo Brand hoặc Category:

```json
{
  "name": "Logitech",
  "slug": "logitech"
}
```

Cập nhật:

```json
{
  "name": "Logitech International"
}
```

### 4.4. Projection API

| Method | Endpoint | Chức năng |
|---|---|---|
| `POST` | `/api/v1/admin/catalog/projections/rebuild` | Rebuild MongoDB từ Event Store |

## 5. Luồng request tạo Product

```mermaid
sequenceDiagram
    autonumber
    participant C as Admin Client
    participant S as Spring Security
    participant CT as ProductCommandController
    participant CB as Axon CommandBus
    participant I as CatalogUniquenessInterceptor
    participant A as ProductAggregate
    participant PG as PostgreSQL
    participant EP as Pooled Event Processor
    participant MG as MongoDB
    participant R as Outbox Relay
    participant K as Kafka

    C->>S: POST /api/v1/admin/products + Bearer JWT
    S->>S: Verify signature, issuer, realm roles
    S->>CT: Authorized request
    CT->>CT: Bean Validation
    CT->>CB: CreateProductCommand
    CB->>I: Handler interceptor
    I->>PG: Check ACTIVE Brand/Category
    I->>PG: Reserve slug and SKU
    I->>A: Continue command
    A->>A: Validate business rules
    A->>PG: Append ProductCreatedEvent
    A->>PG: Write catalog_outbox
    PG-->>CT: Commit command transaction
    CT-->>C: 201 + productId + Location

    PG-->>EP: Read ProductCreatedEvent
    EP->>MG: Upsert product_views
    EP->>PG: Update token_entry

    R->>PG: Lock pending outbox rows
    R->>K: Publish integration event
    R->>PG: Mark PUBLISHED
```

Response command có thể được trả về trước khi Mongo projection hoàn tất. Vì vậy,
GET ngay sau POST có thể gặp một khoảng trễ ngắn. Frontend nên retry GET hoặc
hiển thị trạng thái đang đồng bộ.

## 6. Event Store

Event Store nằm trong PostgreSQL database `catalog`.

### `domain_event_entry`

Lưu toàn bộ domain event:

- `aggregate_identifier`;
- `sequence_number`;
- `payload_type`;
- `payload`;
- `meta_data`;
- `time_stamp`.

`payload` và `meta_data` được lưu dạng PostgreSQL `BYTEA`.

Ví dụ stream của một Product:

```text
ProductCreatedEvent              sequence 0
ProductUpdatedEvent              sequence 1
ProductStatusChangedEvent        sequence 2
ProductMediaSetEvent             sequence 3
```

Khi nhận Update command, Axon:

1. query event theo `aggregate_identifier`;
2. chạy lần lượt các method `@EventSourcingHandler`;
3. phục hồi trạng thái aggregate;
4. chạy `@CommandHandler`;
5. append event mới với sequence tiếp theo.

### `token_entry`

Lưu vị trí từng projection processor đã đọc tới:

- `catalog-product-projection`;
- `catalog-taxonomy-projection`.

Nhờ token này, service restart không cần đọc lại toàn bộ event từ đầu.

### `snapshot_event_entry`

Schema snapshot đã được chuẩn bị, nhưng hiện tại chưa cấu hình snapshot policy tự
động. Aggregate vẫn được rebuild từ domain events.

### `saga_entry` và `association_value_entry`

Được chuẩn bị cho Axon Saga nhưng Catalog hiện chưa sử dụng Saga. Saga sẽ được
dùng phù hợp hơn trong Order Service.

### `dead_letter_entry`

Được chuẩn bị cho dead-letter event processing.

Axon Server bị tắt hoàn toàn:

```yaml
axon:
  axonserver:
    enabled: false
```

Service sử dụng:

```text
EmbeddedEventStore
    └── JpaEventStorageEngine
            └── PostgreSQL
```

## 7. Đồng bộ PostgreSQL sang MongoDB

Không có thao tác sao chép database trực tiếp. Quy trình là:

1. aggregate gọi `AggregateLifecycle.apply(event)`;
2. Axon ghi event vào `domain_event_entry`;
3. `catalog-product-projection` hoặc `catalog-taxonomy-projection` đọc event;
4. Axon gọi method có `@EventHandler`;
5. projection chuyển event thành `ProductView` hoặc `TaxonomyView`;
6. Spring Data MongoDB ghi document;
7. processor cập nhật vị trí trong `token_entry`.

Processors dùng chế độ `pooled`:

```yaml
catalog-product-projection:
  mode: pooled
  source: eventStore
  initial-segment-count: 1
  batch-size: 50
```

Mỗi projection lưu `aggregateVersion`. Nếu event bị giao lại, projection bỏ qua
event cũ hoặc trùng:

```java
if (current.aggregateVersion() >= sequenceNumber) {
    return;
}
```

## 8. Ý nghĩa annotation

### 8.1. Axon annotations

| Annotation | Ý nghĩa |
|---|---|
| `@Aggregate` | Đánh dấu class là Axon aggregate |
| `@AggregateIdentifier` | ID của aggregate/event stream |
| `@CommandHandler` | Method hoặc constructor xử lý command |
| `@TargetAggregateIdentifier` | Route command đến đúng aggregate |
| `@EventSourcingHandler` | Phục hồi state aggregate khi replay event |
| `@EventHandler` | Nhận domain event để cập nhật projection hoặc side effect |
| `@QueryHandler` | Xử lý query gửi qua `QueryGateway` |
| `@ProcessingGroup` | Gom event handler vào một processor |
| `@SequenceNumber` | Inject sequence number trong aggregate stream |

`AggregateLifecycle.apply(...)` không phải annotation. Nó thông báo cho Axon rằng
business operation đã tạo ra một domain event.

### 8.2. Spring Web annotations

| Annotation | Ý nghĩa |
|---|---|
| `@RestController` | Nhận HTTP request và trả JSON |
| `@RequestMapping` | Base path của controller |
| `@GetMapping` | HTTP GET |
| `@PostMapping` | HTTP POST |
| `@PutMapping` | HTTP PUT |
| `@PatchMapping` | HTTP PATCH |
| `@RequestBody` | Parse JSON body thành Java object |
| `@PathVariable` | Lấy giá trị từ URL path |
| `@RequestParam` | Lấy query parameter |
| `@Validated` | Bật validation cho method parameter |
| `@Valid` | Validate object và object lồng nhau |

### 8.3. Jakarta Validation

| Annotation | Ý nghĩa |
|---|---|
| `@NotNull` | Không được null |
| `@NotBlank` | String không null, rỗng hoặc toàn khoảng trắng |
| `@NotEmpty` | Collection phải có phần tử |
| `@Size` | Giới hạn độ dài hoặc số phần tử |
| `@Min`, `@Max` | Giới hạn giá trị số |
| `@PositiveOrZero` | Phải lớn hơn hoặc bằng 0 |
| `@Pattern` | String phải khớp regular expression |

Validation HTTP là lớp bảo vệ đầu tiên. Aggregate vẫn validation lại vì command
có thể đến từ nguồn khác ngoài REST.

### 8.4. JPA annotations

| Annotation | Ý nghĩa |
|---|---|
| `@Entity` | Class ánh xạ PostgreSQL table |
| `@Table` | Chỉ định table và constraint |
| `@Id` | Primary key |
| `@Column` | Cấu hình column |
| `@Enumerated(EnumType.STRING)` | Lưu enum bằng tên thay vì ordinal |
| `@UniqueConstraint` | Tạo unique constraint ở database |
| `@Lock(PESSIMISTIC_WRITE)` | Khóa row khi relay xử lý outbox |
| `@Transactional` | Method chạy trong một database transaction |

Command flow không cần đặt `@Transactional` lên controller. Axon Unit of Work và
Spring transaction manager quản lý transaction của Event Store. Khi command thất
bại, event, unique reservation và outbox cùng rollback.

### 8.5. MongoDB annotations

| Annotation | Ý nghĩa |
|---|---|
| `@Document` | Ánh xạ MongoDB collection |
| `@Id` | MongoDB document ID |
| `@Indexed(unique = true)` | Tạo unique index |
| `@CompoundIndex` | Tạo index nhiều field |
| `@CompoundIndexes` | Khai báo nhiều compound index |

### 8.6. Spring configuration annotations

| Annotation | Ý nghĩa |
|---|---|
| `@Configuration` | Class khai báo cấu hình |
| `@Bean` | Tạo object do Spring quản lý |
| `@Component` | Spring component tổng quát |
| `@Service` | Component chứa application/service logic |
| `@EnableJpaRepositories` | Bật JPA repositories |
| `@EnableMongoRepositories` | Bật Mongo repositories |
| `@ConditionalOnProperty` | Chỉ tạo bean khi property thỏa điều kiện |
| `@Scheduled` | Chạy method theo lịch |
| `@Value` | Inject giá trị cấu hình |
| `@Qualifier` | Chọn đúng bean khi có nhiều bean cùng type |

## 9. Security

Catalog Service là OAuth2 Resource Server:

- xác minh JWT do Keycloak cấp;
- map `realm_access.roles` thành Spring role;
- public catalog được `permitAll`;
- admin yêu cầu `CATALOG_MANAGER` hoặc `ESHOP_ADMIN`;
- stateless, không tạo HTTP session;
- CORS dùng exact-origin allowlist;
- cho phép credential nhưng không dùng wildcard origin;
- bật `X-Content-Type-Options`;
- không cho render trong frame;
- dùng JPA repository và Mongo `Criteria`, không nối raw SQL/query từ request.

`CSRF` bị tắt tại microservice vì service nhận Bearer token trong `Authorization`
header và không dùng cookie session. `HttpOnly`, `SameSite` và CSRF token cho
browser session sẽ nằm ở Next.js BFF. Catalog Service không phát hành cookie.

## 10. Cấu trúc thư mục

```text
catalog-service/
└── src/main/java/com/ngogia/eshop/catalog/
    ├── command/
    │   ├── aggregate/    # Business invariant + Event Sourcing
    │   ├── command/      # Ý định thay đổi hệ thống
    │   ├── controller/   # HTTP write API
    │   ├── event/        # Sự kiện đã xảy ra
    │   ├── data/         # JPA, outbox, interceptor, infrastructure
    │   └── model/        # Request, response, value object
    ├── query/
    │   ├── controller/   # HTTP read API
    │   ├── queries/      # Query messages
    │   ├── projection/   # Event → MongoDB và QueryHandler
    │   ├── data/         # MongoDB documents, repositories, search
    │   └── model/        # Read response
    ├── config/           # Axon, security, S3, repositories
    └── shared/
        ├── exception/    # API exception mapping
        └── model/        # Enum dùng chung
```

Cách chia này giúp phân biệt rõ:

- thành phần thay đổi state;
- command là ý định cần thực hiện;
- event là sự kiện đã xảy ra;
- projection và query chỉ phục vụ đọc;
- infrastructure không bị trộn vào aggregate;
- HTTP contract được tách khỏi domain event.

PostgreSQL là **source of truth**, MongoDB là **read model có thể rebuild**, còn
Kafka là **kênh integration với service khác**. Ba thành phần có vai trò độc lập
và không thay thế lẫn nhau.
