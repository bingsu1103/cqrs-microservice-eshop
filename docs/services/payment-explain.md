# Payment Service — Braintree Sandbox checkout

Trạng thái: `IN PROGRESS`.

## Ranh giới

Payment Service là Saga participant theo MVC/service-layer, không dùng Axon và không Event
Sourcing. PostgreSQL là nguồn sự thật cho payment state; Kafka command inbox và transactional
outbox bảo vệ xử lý lặp và publish sau local transaction.

## Luồng thanh toán mặc định

1. Order phát `CREATE_PAYMENT(orderId, amount, currency)`.
2. Adapter Braintree tạo `provider_txn_ref` duy nhất và URL Hosted Fields của storefront.
3. Payment lưu trạng thái `PENDING`, rồi phát `PaymentPending` kèm `paymentUrl`.
4. Order projection lưu URL; người dùng đã đăng nhập mở trang checkout qua BFF.
5. Browser lấy client token; Braintree Hosted Fields tokenize PAN/CVV trong iframe của provider.
6. Browser gửi nonce tới backend. Backend gọi sandbox `Transaction.sale` với
   `submitForSettlement=true`.
7. Sale thành công cập nhật payment và ghi `PaymentSucceeded` vào outbox trong cùng transaction;
   event quay lại Order Saga qua Kafka.

Frontend không tự tuyên bố thành công: transaction ID từ Braintree server SDK và local outbox mới
là tín hiệu cho Order. Provider request dùng `apiRequestKey` ổn định; request checkout lặp sau khi
payment đã `SUCCEEDED` trả cùng transaction ID.

## Kiểm soát đã có

- không lưu PAN/CVV;
- credential chỉ nhận qua `BRAINTREE_MERCHANT_ID/PUBLIC_KEY/PRIVATE_KEY` và code demo chỉ chấp
  nhận `BRAINTREE_ENVIRONMENT=SANDBOX`;
- PAN/CVV không đi qua BFF, Gateway hoặc Payment Service;
- command dedup theo `commandId`, payment unique theo `orderId` và `provider_txn_ref`;
- optimistic version trên payment và pessimistic lock khi xử lý checkout;
- outbox retry có exponential backoff và trạng thái `DEAD` sau 10 lần.

## Adapter VNPay được giữ lại

`PAYMENT_PROVIDER=VNPAY` bật lại signed URL/IPN. IPN vẫn xác minh HMAC-SHA512, terminal code,
reference, amount và dedup SHA-256 canonical payload. Braintree là mặc định runtime; không có fake
provider trong runtime.

### QUERYDR và refund của VNPay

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

### Reconciliation VNPay và Order integration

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

- sandbox E2E thật với credential chỉ lưu local và thẻ test Braintree;
- xác nhận sandbox merchant account VND;
- Braintree refund/reconciliation;
- full Order–Inventory–Payment Kafka E2E và failure drills.
