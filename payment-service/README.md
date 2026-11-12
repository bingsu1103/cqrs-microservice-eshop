# Payment Service

Payment participant cho Order Saga, triển khai theo MVC/service-layer và tích hợp trực tiếp
VNPay Payment Gateway 2.1.0. Service không lưu PAN/CVV hoặc thông tin xác thực ngân hàng.

## Luồng hiện tại

1. Consume `CREATE_PAYMENT` từ `eshop.payment.commands.v1`.
2. Tạo URL VNPay sandbox đã ký HMAC-SHA512 và lưu payment `PENDING`.
3. Phát `PaymentPending` kèm `paymentUrl` qua transactional outbox.
4. Nhận VNPay IPN tại `GET /api/v1/payments/vnpay/ipn`.
5. Kiểm checksum, terminal code, transaction reference, amount và trạng thái trước khi cập nhật.
6. Phát `PaymentSucceeded` hoặc `PaymentFailed` qua outbox.
7. Cho phép operator truy vấn trạng thái gốc bằng VNPay QUERYDR.
8. Hoàn tiền toàn phần (`02`) hoặc một phần (`03`) qua VNPay refund API với
   `Idempotency-Key`, khóa payment và giới hạn tổng tiền có thể hoàn.

Return URL chỉ phục vụ trải nghiệm trình duyệt. Order chỉ đổi trạng thái thanh toán từ IPN
server-to-server đã xác minh.

## Cấu hình bắt buộc

| Biến | Ý nghĩa |
|---|---|
| `VNPAY_TMN_CODE` | Terminal code VNPay sandbox |
| `VNPAY_HASH_SECRET` | Secret ký/kiểm checksum; không commit |
| `VNPAY_RETURN_URL` | URL frontend sau khi người dùng hoàn tất tại VNPay |
| `VNPAY_API_URL` | QUERYDR/refund endpoint; mặc định là VNPay sandbox |
| `PAYMENT_COMMAND_CONSUMER_ENABLED` | Bật Kafka command consumer |
| `PAYMENT_OUTBOX_RELAY_ENABLED` | Bật Kafka event relay |
| `PAYMENT_RECONCILIATION_ENABLED` | Bật scheduled reconciliation; mặc định `false` |
| `PAYMENT_RECONCILIATION_FIXED_DELAY` | Chu kỳ chạy, mặc định 60 giây |
| `PAYMENT_RECONCILIATION_MINIMUM_AGE` | Tuổi tối thiểu trước đối soát, mặc định `PT5M` |

`VNPAY_CLIENT_IP=127.0.0.1` chỉ phù hợp local sandbox. Trước production cần truyền IP khách
hàng đã được chuẩn hóa từ trusted proxy thay vì dùng giá trị mặc định này.

```bash
mvn -pl payment-service test
mvn -pl payment-service verify
```

Admin API yêu cầu JWT có role `ORDER_MANAGER` hoặc `ESHOP_ADMIN`:

- `POST /api/v1/admin/payments/{paymentId}/provider-query`: QUERYDR chỉ đọc,
  không tự ghi đè local state;
- `POST /api/v1/admin/payments/{paymentId}/refunds`: body
  `{"amount": 50000, "reason": "..."}` và header `Idempotency-Key`.

Refund được giữ `PENDING` nếu VNPay báo đang xử lý hoặc request có kết quả chưa chắc chắn.
Gửi lại cùng idempotency key sẽ dùng lại cùng `vnp_RequestId`; không tạo một refund mới.

Mỗi vòng reconciliation lấy tối đa 50 bản ghi cũ mỗi loại. Payment `PENDING` dùng QUERYDR.
Refund `PENDING` gửi lại đúng refund request cũ với cùng `vnp_RequestId`, tránh suy đoán nhầm
giữa nhiều partial refund. Refund thành công ghi `PaymentRefunded` vào outbox cùng transaction;
Order lưu tổng tiền đã hoàn và chuyển `REFUNDED` khi hoàn đủ.

IPN thành công đến sau local cancellation không bị bỏ qua: Payment trở lại `SUCCEEDED` và phát
`PaymentLateSucceeded`; Order chuyển `PAYMENT_RECOVERY_REQUIRED` để operator hoàn tiền hoặc
điều tra. Service không tự động refund một giao dịch chỉ dựa trên timeout.

## Chưa hoàn tất

- allowlist IPN nguồn ở ingress khi có dải IP chính thức;
- sandbox E2E thật với credential merchant và public HTTPS callback;
