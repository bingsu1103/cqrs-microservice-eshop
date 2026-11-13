# Notification Service — trạng thái triển khai

## 1. Phạm vi hiện tại

Notification dùng template MVC/service-layer + Kafka consumer, không dùng CQRS,
Axon hay gRPC. Module đã có:

- consumer chung cho `eshop.order.events.v1` và `eshop.payment.events.v1`;
- chỉ xử lý `OrderConfirmed`, `PaymentSucceeded`, `OrderCancelled`, bỏ qua event
  hợp lệ không tạo email;
- PostgreSQL inbox/delivery dùng `event_id` làm primary key để chống replay;
- template tiếng Việt version 1, text + HTML có escape dữ liệu động;
- SMTP adapter phù hợp Mailpit local và có thể cấu hình SES SMTP sau này;
- worker khóa pessimistic các delivery đến hạn, retry exponential và chuyển
  `DEAD` rồi phát metadata lỗi sang `eshop.notification.dlt.v1`;
- `Message-ID` ổn định theo `eventId` để hỗ trợ dedup phía SMTP/provider;
- không log recipient hay nội dung email ở mức info.

## 2. Delivery state machine

```text
Kafka event -> PENDING -> SENT
                    \
                     retry: 5s, 10s, 20s, 40s
                       \
                        DEAD -> Kafka DLT
```

Consumer chỉ ghi delivery vào PostgreSQL. Việc SMTP lỗi không rollback Order,
Payment hay offset nghiệp vụ của các service nguồn.

## 3. Contract đầu vào v1

Envelope bắt buộc có `eventId`, `eventType`, `eventVersion=1`, `aggregateId`,
`correlationId`, `occurredAt` và `data`.

| Event | Data bắt buộc |
|---|---|
| `OrderConfirmed` | `recipientEmail`, `orderNumber` |
| `PaymentSucceeded` | `recipientEmail`, `orderNumber`, `amount`, `currency` |
| `OrderCancelled` | `recipientEmail`, `orderNumber`; `reason` tùy chọn |

## 4. Mức bằng chứng và phần còn thiếu

Unit tests xác minh dedup, validation, ignore event không liên quan, cả ba
template, HTML escaping, SMTP MIME, retry/backoff và terminal DLT. JAR và JaCoCo
gate phải pass trước commit.

Chưa thể đánh dấu `DONE` vì Order hiện chưa có integration outbox cho
`OrderConfirmed/OrderCancelled`; Payment `PaymentSucceeded` hiện chỉ chứa
`orderId` và `paymentReference`, chưa có recipient/order snapshot. Cần bổ sung
producer contract đã enrich hoặc một read adapter an toàn, sau đó chạy E2E thật
qua Kafka + PostgreSQL + Mailpit và failure drill DLT.
