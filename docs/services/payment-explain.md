# Payment Service — VNPay vertical slice

Trạng thái: `IN PROGRESS`.

## Ranh giới

Payment Service là Saga participant theo MVC/service-layer, không dùng Axon và không Event
Sourcing. PostgreSQL là nguồn sự thật cho payment state; Kafka command inbox và transactional
outbox bảo vệ xử lý lặp và publish sau local transaction.

## Luồng thanh toán

1. Order phát `CREATE_PAYMENT(orderId, amount, currency)`.
2. Payment tạo `provider_txn_ref` duy nhất và URL VNPay 2.1.0 ký HMAC-SHA512.
3. Payment lưu trạng thái `PENDING`, rồi phát `PaymentPending` kèm `paymentUrl`.
4. Order projection lưu URL để storefront redirect người dùng sang VNPay.
5. VNPay gọi IPN server-to-server. Payment kiểm checksum trước, sau đó kiểm `TmnCode`,
   transaction reference, amount × 100 và trạng thái hiện tại.
6. IPN hợp lệ cập nhật payment và ghi webhook inbox + outbox trong cùng transaction.
7. `PaymentSucceeded` hoặc `PaymentFailed` quay lại Order Saga qua Kafka.

Return URL không được dùng làm bằng chứng thanh toán. Frontend chỉ dùng nó để quay về trang đơn
hàng và đọc trạng thái authoritative từ Order query API.

## Kiểm soát đã có

- không lưu PAN/CVV;
- secret chỉ nhận qua `VNPAY_HASH_SECRET`;
- chữ ký HMAC-SHA512 được so sánh constant-time;
- command dedup theo `commandId`, payment unique theo `orderId` và `provider_txn_ref`;
- webhook dedup theo SHA-256 canonical payload;
- optimistic version trên payment và pessimistic lock khi xử lý IPN;
- outbox retry có exponential backoff và trạng thái `DEAD` sau 10 lần.

## QUERYDR và refund

Hai admin endpoint yêu cầu JWT role `ORDER_MANAGER` hoặc `ESHOP_ADMIN` ở cả Gateway và
Payment Service:

- `POST /api/v1/admin/payments/{paymentId}/provider-query` ký request `querydr`, xác minh
  checksum response rồi trả trạng thái authoritative từ VNPay. Endpoint này hiện chỉ đọc để
  operator điều tra, chưa tự reconcile local state;
- `POST /api/v1/admin/payments/{paymentId}/refunds` yêu cầu `Idempotency-Key`, số tiền dương và
  lý do. Service khóa payment, trừ tổng refund `PENDING/SUCCEEDED`, tự chọn full refund `02`
  hoặc partial refund `03`, rồi gọi trực tiếp VNPay transaction API.

Refund state machine là `PENDING → SUCCEEDED|FAILED`. Payment tạm chuyển
`SUCCEEDED → REFUND_PENDING`; partial refund thành công trả payment về `SUCCEEDED` để có thể
hoàn phần còn lại, còn đủ tổng tiền thì chuyển `REFUNDED`. Response đang xử lý hoặc code `94`
được giữ `PENDING` vì kết quả chưa chắc chắn. Retry cùng idempotency key dùng lại refund và
`vnp_RequestId`, tránh phát sinh yêu cầu hoàn tiền thứ hai.

## Reconciliation và Order integration

Scheduler mặc định tắt và xử lý batch tối đa 50 bản ghi đã cũ hơn ngưỡng cấu hình:

- payment `PENDING` dùng QUERYDR; chỉ transaction type `01`, status `00` mới phát
  `PaymentSucceeded`, còn status terminal `02/04/07/09` phát `PaymentFailed`;
- refund `PENDING` gửi lại đúng refund request với `vnp_RequestId` cũ. Cách này giữ correlation
  chính xác giữa nhiều partial refund, thay vì dùng QUERYDR theo `vnp_TxnRef` để đoán refund `03`;
- lỗi mạng hoặc kết quả chưa chắc chắn vẫn giữ `PENDING` cho vòng sau.

Refund `SUCCEEDED` ghi `PaymentRefunded` vào transactional outbox. Order consumer chuyển event
thành aggregate command. Partial refund tăng `refundedAmount` nhưng giữ trạng thái
`PAID/CONFIRMED`; full refund chuyển Order sang `REFUNDED`. Mongo projection trả tổng tiền đã
hoàn và provider refund reference gần nhất.

IPN success đến sau local cancellation được lưu authoritative thay vì trả “already confirmed”.
Payment phát `PaymentLateSucceeded`; Order chuyển `PAYMENT_RECOVERY_REQUIRED` và giữ payment
reference để operator xử lý. Không tự động refund chỉ vì timeout hoặc thứ tự event bị đảo.

## Việc còn lại

- public HTTPS sandbox E2E với merchant credential thật;
- truyền client IP qua trusted proxy thay vì local default;
- full Order–Inventory–Payment Kafka E2E và failure drills.
