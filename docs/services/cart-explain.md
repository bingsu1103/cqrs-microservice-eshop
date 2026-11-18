# Cart Service — bảng giải thích kỹ thuật

## 1. Trách nhiệm và quyết định kiến trúc

| Hạng mục | Cách triển khai | Lý do |
|---|---|---|
| Kiến trúc service | MVC/service layer: Controller → Service → Domain → Repository | Giỏ hàng là aggregate nhỏ, chưa cần CQRS/Event Sourcing |
| Nguồn dữ liệu | Redis | Truy cập nhanh, dữ liệu tạm thời và có TTL tự hết hạn |
| Source of truth sản phẩm | Catalog Service | Cart chỉ giữ snapshot phục vụ hiển thị |
| Source of truth số lượng | Inventory Service | Không coi số lượng đã kiểm tra lúc thêm là reservation |
| Ownership | JWT claim `sub` | Client không được truyền `ownerId` để đọc giỏ người khác |
| Đồng thời | Compare-and-set bằng Redis Lua và retry hữu hạn | Tránh lost update khi nhiều request sửa cùng giỏ |
| CQRS/Axon/Kafka | Không dùng trong Cart | Không có lợi ích đủ lớn cho dữ liệu tạm; Order mới là service CQRS/Saga |

## 2. Cấu trúc source code

| Package | Thành phần chính | Mục đích |
|---|---|---|
| `controller` | `CartController`, `CartExceptionHandler` | HTTP contract và Problem Details |
| `service` | `CartService` | Điều phối use case và gọi Catalog/Inventory |
| `domain` | `Cart`, `CartItem`, `CartRuleViolation` | Business invariant, tính tổng và mutation bất biến |
| `repository` | `CartRepository`, `RedisCartRepository` | Lưu/đọc Redis, TTL, optimistic CAS |
| `client` | `CatalogClient`, `InventoryClient` | HTTP client đồng bộ có timeout, circuit breaker riêng và một safe retry cho dependency failure |
| `dto` | request/response/validation record | Không expose trực tiếp domain storage format |
| `config` | Redis, RestClient, JWT, CORS | Cấu hình kỹ thuật tách khỏi nghiệp vụ |

## 3. Domain model

| Model | Trường quan trọng | Quy tắc |
|---|---|---|
| `Cart` | `ownerId`, map item theo `skuId`, `version`, `updatedAt`, `expiresAt` | Tối đa 50 SKU, cùng một currency, version tăng sau mỗi mutation |
| `CartItem` | product/SKU snapshot, giá, option, ảnh, quantity, catalog version | Quantity 1–99, giá không âm, `lineTotal` dùng exact arithmetic |

Giá tiền dùng số nguyên nhỏ nhất của currency, không dùng `double`. Ví dụ
`1_290_000 VND` được lưu là `1290000`, tránh sai số dấu phẩy động.

## 4. API contract

| Method | Endpoint | Request chính | Kết quả |
|---|---|---|---|
| `GET` | `/api/v1/cart` | Không có body | Giỏ hiện tại hoặc giỏ rỗng |
| `POST` | `/api/v1/cart/items` | `productId`, `skuId`, `quantity` | Thêm/gộp quantity sau khi validate |
| `PUT` | `/api/v1/cart/items/{skuId}` | `quantity` | Thay quantity hiện tại |
| `DELETE` | `/api/v1/cart/items/{skuId}` | — | Xóa một SKU |
| `DELETE` | `/api/v1/cart` | — | `204`, xóa toàn bộ giỏ |
| `POST` | `/api/v1/cart/validate` | — | Báo cart hợp lệ và danh sách issue checkout |

Mọi endpoint đều authenticated. API không nhận `ownerId`; controller lấy
`jwt.getSubject()` và truyền xuống service/repository.

## 5. Luồng add item

| Bước | Thành phần | Xử lý |
|---:|---|---|
| 1 | Gateway + Cart Security | Xác minh issuer, signature, expiry, audience; lấy JWT `sub` |
| 2 | Controller | Validate UUID/quantity từ request |
| 3 | Catalog Client | Yêu cầu product active và SKU thuộc product |
| 4 | Inventory Client | Đọc `available` hiện tại của SKU |
| 5 | Service/Domain | Tạo snapshot, gộp quantity, kiểm tra giới hạn/currency/stock |
| 6 | Redis Repository | Đọc JSON + version hiện tại, chạy Lua compare-and-set |
| 7 | Redis | Ghi nguyên giỏ và reset sliding TTL 30 ngày |
| 8 | Controller | Trả cart response đã tính subtotal |

Nếu request khác sửa cùng key giữa bước đọc và ghi, Lua trả thất bại. Repository
đọc lại và thử tối đa 10 lần; hết ngân sách trả HTTP 409 có `retryable=true`.

## 6. Redis storage

| Thuộc tính | Cách triển khai |
|---|---|
| Key | `eshop:cart:v1:<sha256(jwt-sub)>` |
| Value | JSON của toàn bộ `Cart` |
| TTL mặc định | 30 ngày, gia hạn khi mutation thành công |
| Atomicity | Một Lua script so sánh raw value cũ rồi `SET ... PX` |
| Clear | Xóa đúng key của authenticated subject |

Hash subject giảm lộ định danh khi xem key Redis. Đây không phải encryption; ACL,
network policy và encryption-at-rest vẫn là trách nhiệm của hạ tầng production.

Catalog/Inventory call giữ connect timeout 2 giây và read timeout 5 giây. Chỉ
`DownstreamServiceUnavailable` được retry một lần; 404/Product/SKU business rejection không retry
và không làm circuit breaker hiểu sai là outage. Khi breaker mở, Cart trả dependency-unavailable
ngay thay vì tiếp tục chiếm connection tới service đang lỗi.

## 7. Checkout revalidation

`POST /validate` không giữ kho và không tạo Order. Nó đọc lại từng item từ
Catalog/Inventory và có thể trả:

| Issue code | Ý nghĩa |
|---|---|
| `EMPTY_CART` | Không có item để checkout |
| `PRODUCT_UNAVAILABLE` | Product bị ẩn/xóa/không active |
| `SKU_UNAVAILABLE` | SKU không còn thuộc product hoặc không bán |
| `PRICE_CHANGED` | Giá/currency khác snapshot trong cart |
| `INSUFFICIENT_STOCK` | Available nhỏ hơn quantity |
| `DOWNSTREAM_UNAVAILABLE` | Catalog hoặc Inventory tạm lỗi |

Kết quả này chỉ hỗ trợ UX. Khi tạo Order, Order Service vẫn phải lấy snapshot mới
và thực hiện reservation nguyên tử tại Inventory; không được tin kết quả validate
cũ vì stock có thể đổi ngay sau đó.

## 8. Security và HTTP

| Kiểm soát | Trạng thái |
|---|---|
| JWT issuer/signature/expiry | Có, Spring OAuth2 Resource Server |
| Audience `api-gateway` | Có |
| Ownership từ immutable subject | Có |
| Exact CORS allowlist | Có; mặc định `http://localhost:3000` |
| Cookie | Gateway loại bỏ request `Cookie`; Cart là stateless Bearer API |
| CSRF | Disable hợp lệ tại Cart vì không xác thực bằng cookie |
| Security headers | `nosniff`, deny framing |
| Input validation | Jakarta Validation + domain invariant |
| SQL injection | Không áp dụng vì Cart không dùng SQL; Redis key/value không ghép command |
| Error format | RFC 9457 Problem Details, kèm correlation ID nếu có |

## 9. HTTP status chính

| Tình huống | Status |
|---|---:|
| Thành công | `200` hoặc clear `204` |
| Request validation sai | `400` |
| Thiếu/sai token | `401` |
| Không đủ quyền | `403` |
| Rule/stock/catalog conflict hoặc concurrent update | `409` |
| Catalog/Inventory unavailable | `503` |

## 10. Kiểm thử và quality gate

| Hạng mục | Kết quả |
|---|---:|
| Tổng test Cart | 24 pass |
| Line coverage | 94.01% |
| Branch coverage | 82.35% |
| Gate bắt buộc | 80% line, 70% branch |
| Redis integration | Redis 7.4 Testcontainers |
| Concurrent mutation | 20 request đồng thời, đủ 20 item và version 20 |
| Failure coverage | CAS hết retry, JSON hỏng, owner mismatch |
| Downstream contract | Catalog/Inventory success và error mapping |

## 11. Ranh giới với Order Service

Cart không phải Order và không đảm bảo giá/kho được giữ. Order Service tiếp theo
sẽ sở hữu order lifecycle, CQRS/Event Sourcing và Saga; Inventory reservation và
Payment transaction chỉ bắt đầu sau lệnh tạo order.
