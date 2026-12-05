# Order Service — giải thích kỹ thuật và trạng thái triển khai

## 1. Trách nhiệm và kiến trúc

| Hạng mục | Cách triển khai |
|---|---|
| Nghiệp vụ sở hữu | Checkout, Order lifecycle, snapshot giá/địa chỉ, orchestration Saga |
| Command side | Axon Command Gateway + Event-Sourced `OrderAggregate` |
| Write store | PostgreSQL Axon JPA event store |
| Query side | Axon Query Gateway + MongoDB `order_views` |
| Saga state | Axon Saga JPA trong PostgreSQL |
| Liên service | Transactional workflow outbox/inbox + Kafka, at-least-once |
| Axon Server | Không dùng; connector bị exclude khỏi Maven dependency |

Order dùng CQRS vì trạng thái đơn, audit history và workflow dài có giá trị rõ
ràng. Cart và Inventory vẫn là MVC vì không cần Event Sourcing.

## 2. Cấu trúc package

| Package | Vai trò |
|---|---|
| `command/aggregate` | State machine và invariant của Order |
| `command/command` | Ý định thay đổi state |
| `command/event` | Sự kiện domain bất biến được lưu PostgreSQL |
| `command/service` | Checkout, Cart validation, tạo command |
| `command/data` | Idempotency key và Axon command interceptor |
| `query/data` | Mongo document/repository |
| `query/projection` | Đọc event và cập nhật Mongo; xử lý query |
| `saga` | Saga, workflow outbox, Kafka command relay |
| `integration` | Kafka participant event consumer và inbox chống duplicate |
| `notification` | Snapshot recipient và transactional outbox cho email event đã enrich |
| `config` | Axon JPA, Mongo/JPA repo, JWT, CORS, HTTP client |
| `shared` | Status và Problem Details dùng chung trong service |

## 3. API

| Method | Endpoint | Kết quả chính |
|---|---|---|
| `POST` | `/api/v1/orders` | `201` đơn mới; `200` nếu replay cùng idempotency key |
| `GET` | `/api/v1/orders` | Trang đơn của JWT subject, size 1–100 |
| `GET` | `/api/v1/orders/{id}` | Chi tiết nếu đúng owner; ngược lại `404` |
| `POST` | `/api/v1/orders/{id}/cancel` | Phát lệnh bắt đầu compensation nếu được phép |
| `GET` | `/api/v1/admin/orders` | Danh sách vận hành, lọc theo trạng thái, từ khóa, khoảng thời gian và phân trang |
| `GET` | `/api/v1/admin/orders/{id}` | Chi tiết projection của đơn cho vận hành |
| `POST` | `/api/v1/admin/orders/{id}/force-cancel` | Hủy cưỡng bức đơn với lý do audit khi trạng thái cho phép |

Body tạo đơn chỉ chứa shipping address. Giá, SKU và quantity được Order gọi
`POST /api/v1/cart/validate` bằng chính bearer token để lấy snapshot phía server.
`Idempotency-Key` dài 1–128 ký tự và unique theo `(customer_id, key)`.

## 4. Luồng checkout và CQRS

```mermaid
sequenceDiagram
    participant C as Client/BFF
    participant O as Order API
    participant Cart as Cart Service
    participant A as Order Aggregate
    participant PG as PostgreSQL
    participant P as Projection
    participant M as MongoDB

    C->>O: POST /orders + JWT + Idempotency-Key
    O->>PG: check idempotency key
    O->>Cart: POST /cart/validate
    Cart-->>O: trusted item/price snapshot
    O->>A: PlaceOrderCommand
    A->>PG: append OrderPlacedEvent
    PG-->>P: tracked event processor
    P->>M: upsert order_view
    O-->>C: 201 + orderId
    C->>O: GET /orders/{id}
    O->>M: QueryGateway/QueryHandler
    M-->>C: denormalized OrderResponse
```

Write và read đã tách thật: write không ghi `order_views` trực tiếp; projection
consume event trong PostgreSQL rồi cập nhật Mongo. Query API không reconstruct
aggregate và không đọc event table.

Mongo là read database phù hợp vì một document chứa lines, shipping address và
trạng thái để đọc nhanh. PostgreSQL event store mới là source of truth; Mongo có
thể rebuild và không được coi là bản backup nghiệp vụ.

## 5. Order state machine

| Event | Trạng thái sau event |
|---|---|
| `OrderPlacedEvent` | `PENDING` |
| `StockReservedEvent` | `STOCK_RESERVED` |
| `PaymentPendingEvent` | `PAYMENT_PENDING` |
| `PaymentSucceededEvent` | `PAID` |
| `PaymentFailedEvent` | `PAYMENT_FAILED` |
| `OrderConfirmedEvent` | `CONFIRMED` |
| `OrderCancellationStartedEvent` | `CANCELLING` |
| `OrderCancelledEvent` | `CANCELLED` |

Aggregate từ chối transition sai thứ tự. Result command lặp lại được xử lý
idempotent; payment success lặp với reference khác bị từ chối.

## 6. Saga và transactional messaging

`OrderSaga` bắt đầu khi có `OrderPlacedEvent`. Saga không gọi HTTP/Kafka trực
tiếp mà ghi action vào `order_workflow_outbox` trong local transaction:

| Saga event | Outbox action |
|---|---|
| Order placed | `RESERVE_STOCK` |
| Stock reserved | `CREATE_PAYMENT` |
| Payment succeeded | `CONFIRM_STOCK` |
| Payment failed | `RELEASE_STOCK` |
| Cancellation khi payment pending | `CANCEL_PAYMENT` + có thể `RELEASE_STOCK` |

Relay publish envelope version 1 sang `eshop.inventory.commands.v1` hoặc
`eshop.payment.commands.v1`. Publish lỗi được retry exponential tối đa 5 phút;
sau 10 lần chuyển `DEAD` để vận hành can thiệp. Relay mặc định tắt cho đến khi
participant consumers và Kafka được bật theo môi trường.

Inventory participant đã consume `RESERVE_STOCK`, `CONFIRM_STOCK`,
`RELEASE_STOCK`; dùng durable command inbox, batch reservation có compensation
trong local transaction và phát result event cấp order qua transactional outbox.
Payment participant consume `CREATE_PAYMENT` và `CANCEL_PAYMENT`.

Chiều về, consumer nhận event version 1, kiểm tra `eventId`, ghi
`order_integration_inbox`, rồi gửi command vào Aggregate. Các event contract đã
khóa gồm `StockReservationCompleted/Rejected`, `PaymentPending/Succeeded/Failed`,
`StockConfirmationCompleted`, `StockReleaseCompleted` và
`PaymentCancellationCompleted`.

Khi checkout, Order snapshot email đã được JWT xác thực vào domain event. Một
subscribing processor ghi `order_notification_context` và
`order_notification_outbox` trong cùng local transaction với event lifecycle.
Relay phát `PaymentSucceeded`, `OrderConfirmed`, `OrderCancelled` đã enrich sang
`eshop.order.events.v1`; Notification vì vậy không phải join PII hay nghe raw
Payment event thiếu recipient. Relay này mặc định tắt và được bật bằng
`ORDER_NOTIFICATION_RELAY_ENABLED=true` khi Kafka và Notification đã sẵn sàng.

## 7. Database đơn giản

| Storage/table/collection | Mục đích |
|---|---|
| `domain_event_entry` | Domain event source of truth theo aggregate/version |
| `snapshot_event_entry` | Snapshot tùy chọn cho aggregate dài |
| `token_entry` | Checkpoint của tracked projection processor |
| `saga_entry`, `association_value_entry` | Saga state và lookup theo order ID |
| `dead_letter_entry` | Event processing failure cần recovery |
| `order_idempotency_key` | Chống duplicate checkout |
| `order_workflow_outbox` | Command ra Inventory/Payment |
| `order_integration_inbox` | Event đã consume, chống side effect lặp |
| `order_notification_context` | Recipient/order snapshot phục vụ email |
| `order_notification_outbox` | Integration event đã enrich gửi Notification |
| Mongo `order_views` | Read model theo customer/order |

Flyway quản lý schema V1–V6; Hibernate chạy `ddl-auto=validate`, không tự sửa
production schema. JPA repository dùng bind parameter, không nối SQL từ input.

## 8. Security và transaction

| Kiểm soát | Triển khai |
|---|---|
| Authentication | Keycloak JWT issuer/signature/expiry |
| Audience | Bắt buộc `api-gateway` |
| Ownership | JWT `sub`; request không nhận customer ID |
| CORS | Exact allowlist, mặc định `http://localhost:3000` |
| Cookie/CSRF | Stateless bearer API; cookie bị Gateway loại bỏ; CSRF disable hợp lệ |
| Input | Jakarta Validation + aggregate invariant |
| SQL injection | Spring Data JPA/bind parameter; không ghép query từ request |
| Local ACID | Axon Unit of Work + Spring transaction/JPA |
| Distributed transaction | Saga + compensation, không 2PC |

## 9. Kiểm thử và quality gate

| Hạng mục | Kết quả lần verify gần nhất |
|---|---:|
| Tests được phát hiện | 61 |
| Failures/errors | 0 |
| Container test | passed với PostgreSQL và MongoDB thật qua Testcontainers |
| Cross-service system test | passed với Kafka, 3 PostgreSQL, MongoDB; 2 business paths |
| Line coverage | 89.49% (775/866) |
| Branch coverage | 75.37% (257/341) |
| Gate | 80% line, 70% branch |

Testcontainers integration test kiểm tra PostgreSQL event/Saga/inbox/outbox và Mongo projection.
System test chạy Order–Inventory–Payment qua Kafka thật cho cả thanh toán thành công và thiếu tồn
kho. Braintree client là test double ở đúng provider boundary; không có fake provider trong runtime.

## 10. Trạng thái hoàn tất

- Inventory đã consume batch workflow command, chống replay bằng inbox và phát
  result event cấp order; granular stock audit event được Order bỏ qua;
- Payment Service đã có Braintree Sandbox Hosted Fields/sale/refund làm demo mặc định;
  `PaymentRefunded` Kafka outbox dùng chung cho các provider. VNPay signed URL, verified/idempotent
  IPN, QUERYDR, refund, reconciliation và late-success recovery vẫn được giữ như adapter tùy chọn;
  external sandbox E2E với merchant credential thật được ghi `BLOCKED` ở Payment và không chặn
  việc xác nhận Order Saga nội bộ;
- timeout scheduler persistent đã xử lý `PENDING`, `STOCK_RESERVED`, `PAYMENT_PENDING` quá hạn;
- checkout gọi Cart validation với connect timeout 2 giây, read timeout 5 giây, một retry cho lỗi
  transient và circuit breaker riêng; HTTP 4xx/business rejection không retry;
  manual `force-cancel` chỉ dành cho order chưa thanh toán và yêu cầu role operator;
- shadow rebuild dừng projection processor, replay đến Axon head token, tạo index, atomic rename
  shadow/live có backup rollback rồi resume processor;
- enriched notification outbox và consumer contract đã được verify qua Kafka, PostgreSQL,
  Mailpit và DEAD/DLT failure drill;
- full Kafka happy path/insufficient-stock compensation qua ba service đã pass với hạ tầng thật;
- trạng thái Saga được kiểm thử qua chu kỳ serialize/deserialize để tránh mất `orderId`, amount và
  currency sau khi lưu xuống PostgreSQL.

Order Service đạt `DONE` trong phạm vi software/internal integration. External provider sandbox
evidence được theo dõi riêng ở Payment Service và không bị trình bày sai thành bằng chứng đã chạy.
