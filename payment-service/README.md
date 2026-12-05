# Payment Service

Payment participant cho Order Saga, triển khai theo MVC/service-layer. Provider demo mặc định là
Braintree Sandbox với Hosted Fields; adapter VNPay 2.1.0 được giữ lại nhưng không kích hoạt mặc định.
Service không lưu PAN/CVV.

## Luồng Braintree Sandbox

1. Consume `CREATE_PAYMENT` từ `eshop.payment.commands.v1`.
2. Tạo reference `bt_...`, lưu payment `PENDING` và phát `PaymentPending` kèm URL storefront.
3. Trang `/payment/braintree/{reference}` lấy client token qua BFF/Gateway.
4. Hosted Fields gửi dữ liệu thẻ trực tiếp tới Braintree và trả payment method nonce.
5. Frontend gửi nonce tới `POST /api/v1/payments/braintree/{reference}/checkout`.
6. Payment Service gọi `Transaction.sale(... submitForSettlement=true)` trong Sandbox.
7. Sale thành công cập nhật payment và ghi `PaymentSucceeded` vào transactional outbox trong
   cùng local transaction. `apiRequestKey` ổn định bảo vệ retry qua ranh giới provider; request lặp
   sau thành công trả lại transaction hiện có, không phát event mới.

Hai checkout endpoint đều yêu cầu JWT. Gateway chỉ route `/api/v1/payments/braintree/**`; cookie
của BFF không được forward xuống service.

## Cấu hình Braintree bắt buộc

| Biến | Ý nghĩa |
|---|---|
| `PAYMENT_PROVIDER` | Mặc định `BRAINTREE`; đặt `VNPAY` để bật adapter cũ |
| `BRAINTREE_ENVIRONMENT` | Bắt buộc là `SANDBOX`; code demo từ chối môi trường khác |
| `BRAINTREE_MERCHANT_ID` | Merchant ID của sandbox |
| `BRAINTREE_PUBLIC_KEY` | Public key của sandbox |
| `BRAINTREE_PRIVATE_KEY` | Private key của sandbox; không commit |
| `BRAINTREE_MERCHANT_ACCOUNT_ID` | Tùy chọn; dùng khi sandbox có merchant account VND riêng |
| `BRAINTREE_CHECKOUT_BASE_URL` | Mặc định `http://localhost:3000/payment/braintree` |
| `BRAINTREE_CONNECT_TIMEOUT` / `BRAINTREE_READ_TIMEOUT` | `PT2S` / `PT10S` |
| `VNPAY_CONNECT_TIMEOUT` / `VNPAY_READ_TIMEOUT` | `PT2S` / `PT10S` |
| `PAYMENT_COMMAND_CONSUMER_ENABLED` | Bật Kafka command consumer |
| `PAYMENT_OUTBOX_RELAY_ENABLED` | Bật Kafka event relay |

Copy `payment-service/.env.example` thành một file local bị Git ignore hoặc export trực tiếp trong
terminal. Không đặt credential thật vào `application.yml`.

Braintree và VNPay có circuit breaker riêng. Mỗi synchronous provider call chỉ có một attempt;
sale/refund timeout không được gửi lại mù mà đi qua persisted state, provider request key và
reconciliation. Khi khởi động Payment, `sun.net.http.retryPost=false` được đặt trước khi tạo SDK
Braintree để JDK không tự phát lại POST sau khi mất response. Provider 4xx/not-found không được
tính vào outage circuit nhưng vẫn được trả về dưới dạng provider failure.

```bash
mvn -pl payment-service test
mvn -pl payment-service verify
```

## Adapter VNPay được giữ lại

Khi `PAYMENT_PROVIDER=VNPAY`, luồng signed URL, IPN, QUERYDR, refund, reconciliation và
late-success recovery cũ hoạt động như trước. Admin provider-query chỉ nhận payment VNPay.
Reconciliation và admin refund tự chọn adapter theo provider đã lưu trên payment, nên cả giao dịch
VNPay cũ và Braintree mới đều dùng chung state machine/idempotency contract.

## Refund Braintree

`POST /api/v1/admin/payments/{paymentId}/refunds` hỗ trợ full/partial refund Braintree bằng
`Transaction.refund`, truyền `apiRequestKey` ổn định từ refund record để provider deduplicate retry.
Braintree chỉ chấp nhận refund sau khi sale ở trạng thái settling/settled; yêu cầu quá sớm bị đánh
dấu `FAILED` và operator có thể gửi yêu cầu mới sau khi settlement tiến triển. Refund thành công
vẫn phát `PaymentRefunded` qua transactional outbox như VNPay.

Reconciliation tìm sale Braintree theo `orderId` và amount để phục hồi response bị mất. Trạng thái
được provider chấp nhận phát `PaymentSucceeded`, trạng thái từ chối terminal phát `PaymentFailed`,
còn không tìm thấy/nhiều kết quả/trạng thái chuyển tiếp vẫn để `PENDING`. Refund pending được gửi
lại với đúng `apiRequestKey`, nên retry không tạo refund mới.

## Chưa hoàn tất

- chạy sandbox E2E với credential chỉ lưu local và một thẻ test Braintree;
- xác nhận hoặc tạo sandbox merchant account hỗ trợ VND rồi cấu hình `BRAINTREE_MERCHANT_ACCOUNT_ID`;
- full Order–Inventory–Payment Kafka E2E và failure drills.
