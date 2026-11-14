# Inventory Service — bảng giải thích kỹ thuật

## 1. Trách nhiệm và quyết định kiến trúc

| Hạng mục | Cách triển khai | Lý do |
|---|---|---|
| Nguồn dữ liệu chính | PostgreSQL | Tồn kho cần transaction và ràng buộc nhất quán mạnh |
| Kiến trúc service | MVC/service layer: Controller → Service → Domain → Repository | Nghiệp vụ tồn kho hiện chưa cần tách read model riêng |
| CQRS/Axon/MongoDB | Không dùng trong Inventory | Tránh tăng độ phức tạp khi đọc và ghi đều trên một aggregate nhỏ |
| Transaction | `@Transactional` của Spring | Item, reservation, ledger và outbox cùng commit hoặc cùng rollback |
| Chống overselling | `PESSIMISTIC_WRITE` trên dòng `inventory_items` | Serialize các thay đổi đồng thời trên cùng một SKU |
| Bảo vệ ghi cũ | JPA `@Version` | Phát hiện optimistic stale update ngoài luồng khóa chính |
| Idempotency | `Idempotency-Key`, unique constraint và PostgreSQL advisory lock | Retry cùng request không cộng/trừ kho hai lần, kể cả nhiều replica |
| Phát event | Transactional Outbox | Event chỉ tồn tại nếu thay đổi tồn kho đã commit |
| Xác thực | OAuth2 Resource Server, JWT Keycloak | Inventory tự bảo vệ kể cả khi bị gọi không qua Gateway |

## 2. Cấu trúc source code

| Package/thư mục | Thành phần chính | Mục đích |
|---|---|---|
| `controller` | `InventoryQueryController`, `InventoryAdminController`, `InventoryReservationController` | Nhận HTTP request, validate DTO và trả response |
| `service` | `InventoryService` | Điều phối use case và đặt transaction boundary |
| `domain` | `InventoryItem`, `StockReservation`, `StockLedgerEntry` | Chứa trạng thái và business invariants |
| `repository` | Các Spring Data JPA repository, `InventoryIdempotencyLock` | Đọc/ghi PostgreSQL, locking và paging |
| `dto` | Request/response record | Contract HTTP, không expose trực tiếp entity |
| `event` | Outbox entity, event envelope, relay | Lưu và phát integration event qua Kafka |
| `config` | Security, JWT audience, role converter | Cấu hình kỹ thuật và authorization |
| `db/migration` | Flyway `V1__create_inventory_schema.sql` | Quản lý schema có version |

## 3. Domain model

| Entity | Vai trò | Dữ liệu quan trọng | Quy tắc |
|---|---|---|---|
| `InventoryItem` | Số lượng chuẩn của một SKU | `skuId`, `onHand`, `reserved`, `version` | `available = onHand - reserved`; không được âm; `reserved <= onHand` |
| `StockReservation` | Giữ hàng cho một order | `orderId`, `skuId`, `quantity`, `status`, `expiresAt` | Unique `(orderId, skuId)`; trạng thái `ACTIVE`, `RELEASED`, `CONFIRMED` |
| `StockLedgerEntry` | Audit log bất biến | operation, delta, snapshot sau thay đổi, actor, correlation ID | Chỉ insert, không update/delete trong nghiệp vụ |
| `InventoryOutboxEvent` | Event chờ publish | type, payload, status, attempts, availableAt | Retry có backoff; tối đa 10 lần rồi chuyển `DEAD` |

## 4. Ý nghĩa các số lượng

| Thuộc tính | Ý nghĩa | Thay đổi khi reserve | Thay đổi khi release | Thay đổi khi confirm |
|---|---:|---:|---:|---:|
| `onHand` | Hàng vật lý đang sở hữu | Không đổi | Không đổi | Giảm `quantity` |
| `reserved` | Hàng đang giữ cho order | Tăng `quantity` | Giảm `quantity` | Giảm `quantity` |
| `available` | Hàng còn có thể bán | Giảm `quantity` | Tăng `quantity` | Không đổi |

Ví dụ ban đầu `onHand=10`, `reserved=0`, `available=10`. Reserve 2 tạo
`10/2/8`; confirm reservation đó tạo `8/0/8`.

## 5. API contract

| Method | Endpoint | Quyền | Mục đích |
|---|---|---|---|
| `GET` | `/api/v1/inventory/skus/{skuId}/availability` | Public | Xem `onHand`, `reserved`, `available` |
| `POST` | `/api/v1/admin/inventory/adjustments` | `inventory-manager`, `eshop-admin` | Nhập kho hoặc điều chỉnh tồn vật lý |
| `GET` | `/api/v1/admin/inventory/skus` | `inventory-manager`, `eshop-admin` | Danh sách phân trang; lọc SKU và low-stock threshold |
| `GET` | `/api/v1/admin/inventory/skus/{skuId}/ledger?size=20` | `inventory-manager`, `eshop-admin` | Xem lịch sử bất biến, tối đa 100 dòng |
| `GET` | `/api/v1/admin/inventory/reservations` | `inventory-manager`, `eshop-admin` | Danh sách reservation theo status, order, SKU và hạn giữ |
| `POST` | `/api/v1/admin/inventory/reservations/{orderId}/{skuId}/release` | `inventory-manager`, `eshop-admin` | Manual release có actor/correlation audit |
| `POST` | `/api/v1/inventory/reservations` | `order-manager`, `eshop-admin` | Giữ hàng cho order |
| `GET` | `/api/v1/inventory/reservations/{orderId}/{skuId}` | `order-manager`, `eshop-admin` | Xem reservation |
| `POST` | `/api/v1/inventory/reservations/{orderId}/{skuId}/release` | `order-manager`, `eshop-admin` | Trả hàng đã giữ |
| `POST` | `/api/v1/inventory/reservations/{orderId}/{skuId}/confirm` | `order-manager`, `eshop-admin` | Chốt xuất hàng |

## 6. Request flow

| Bước | Adjust stock | Reserve stock |
|---:|---|---|
| 1 | Gateway xác thực role Inventory | Gateway xác thực role Order |
| 2 | Controller validate body và `Idempotency-Key` | Controller validate order/SKU/quantity |
| 3 | `InventoryService` mở transaction | `InventoryService` mở transaction |
| 4 | Advisory lock theo idempotency key | Lock dòng SKU bằng `PESSIMISTIC_WRITE` |
| 5 | Tạo item nếu SKU chưa có, sau đó lock item | Tìm reservation cũ để xử lý retry idempotent |
| 6 | Domain kiểm tra điều chỉnh không làm kho âm | Domain kiểm tra `quantity <= available` |
| 7 | Ghi ledger và outbox | Ghi reservation, ledger và outbox |
| 8 | Commit toàn bộ | Commit toàn bộ |

Nếu bất kỳ bước ghi nào lỗi, transaction rollback nên không có tình trạng tồn kho
đã đổi nhưng ledger hoặc event bị thiếu.

## 7. Database schema

| Bảng | Primary/unique key | Nội dung | Ghi chú |
|---|---|---|---|
| `inventory_items` | PK `sku_id` | Tổng kho và tổng đang giữ | Có check constraint và `version` |
| `stock_reservations` | PK `id`, unique `(order_id, sku_id)` | Reservation theo order/SKU | Index `(status, expires_at)` cho expiry job |
| `stock_ledger` | PK `id`, unique nullable `idempotency_key` | Nhật ký mọi thay đổi | Index SKU + thời gian giảm dần |
| `inventory_outbox` | PK `id` | Event chưa/đã publish | Index theo status và thời điểm retry |

## 8. Reservation state machine

| Trạng thái hiện tại | Lệnh | Kết quả | Tác động kho |
|---|---|---|---|
| Chưa có | Reserve | `ACTIVE` | `reserved += quantity` |
| `ACTIVE` | Release/expire | `RELEASED` | `reserved -= quantity` |
| `ACTIVE` | Confirm | `CONFIRMED` | `onHand -= quantity`, `reserved -= quantity` |
| `RELEASED` | Release lại | Vẫn `RELEASED` | Không đổi, idempotent |
| `CONFIRMED` | Confirm lại | Vẫn `CONFIRMED` | Không đổi, idempotent |
| `RELEASED` | Confirm | HTTP 409 | Rollback |
| `CONFIRMED` | Release | HTTP 409 | Rollback |

Reservation mặc định hết hạn sau 15 phút. Scheduler gọi lại chính use case release,
do đó manual release và automatic expiry dùng cùng locking, ledger và outbox.

## 9. Integration events

| Event | Khi phát sinh | Consumer dự kiến |
|---|---|---|
| `StockAdjusted` | Admin nhập/điều chỉnh kho | Analytics, notification, search projection |
| `StockReserved` | Order giữ hàng thành công | Order Saga |
| `StockReleased` | Hủy hoặc hết hạn giữ hàng | Order Saga, notification |
| `StockConfirmed` | Thanh toán/đặt hàng được chốt | Order Saga, fulfillment |

Event được ghi vào `inventory_outbox` trong cùng transaction với business data.
Relay đọc bản ghi `PENDING`, publish JSON lên topic
`eshop.inventory.events.v1`, rồi chuyển sang `PUBLISHED`. Đây không phải Event
Sourcing: PostgreSQL entity vẫn là state hiện tại, còn ledger/outbox phục vụ audit
và integration.

## 10. HTTP status và lỗi

| Tình huống | Status | Dạng response |
|---|---:|---|
| Thành công | `200` | JSON DTO |
| JWT thiếu/sai | `401` | `application/problem+json` |
| Không đủ role | `403` | `application/problem+json` |
| SKU/reservation không tồn tại | `404` | `application/problem+json` |
| Validation sai | `400` | Problem Details kèm map `errors` |
| Thiếu hàng, state transition sai, idempotency conflict | `409` | `application/problem+json` |

## 11. Security checklist

| Kiểm soát | Trạng thái |
|---|---|
| JWT signature, issuer, expiry | Có |
| Audience `api-gateway` | Có |
| Keycloak realm role mapping | Có |
| Authorization tại Gateway và Inventory | Có, defense in depth |
| Exact CORS allowlist | Có |
| Stateless API, không dùng cookie | Có |
| ORM parameter binding chống SQL injection | Có |
| Request validation | Có |
| Correlation ID trong error/audit/event | Có |

## 12. Kiểm thử hiện tại

| Hạng mục | Kết quả |
|---|---:|
| Tổng test | 36 pass |
| Line coverage | 98.15% |
| Branch coverage | 87.50% |
| Database integration | PostgreSQL 17 Testcontainers |
| Flyway + Hibernate validation | Pass |
| No-oversell | 20 request đồng thời, kho 10: đúng 10 thành công |
| Duplicate reserve concurrency | Chỉ tạo một reservation và một lần thay đổi kho |

