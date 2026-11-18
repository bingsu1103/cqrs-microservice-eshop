# Notification Service — trạng thái triển khai

## 1. Phạm vi hiện tại

Notification dùng template MVC/service-layer + Kafka consumer, không dùng CQRS,
Axon hay gRPC. Module đã có:

- consumer cho `eshop.order.events.v1`; Order phát cả ba event đã enrich để tránh
  Notification phải join PII hoặc consume raw Payment event thiếu recipient;
- chỉ xử lý `OrderConfirmed`, `PaymentSucceeded`, `OrderCancelled`, bỏ qua event
  hợp lệ không tạo email;
- PostgreSQL inbox/delivery dùng `event_id` làm primary key để chống replay;
- template tiếng Việt version 1, text + HTML có escape dữ liệu động;
- SMTP adapter phù hợp Mailpit local và có thể cấu hình SES SMTP sau này;
- SMTP connect/read/write đều có timeout; không chồng circuit breaker/generic retry lên worker;
- worker khóa pessimistic các delivery đến hạn, retry exponential và chuyển
  `DEAD` rồi phát metadata lỗi sang `eshop.notification.dlt.v1`;
- `Message-ID` ổn định theo `eventId` để hỗ trợ dedup phía SMTP/provider;
- không log recipient hay nội dung email ở mức info.

Admin API đi qua Gateway, yêu cầu `ESHOP_ADMIN`, và chỉ trả metadata đã redacted:

- `GET /api/v1/admin/notifications` — list/filter delivery có phân trang;
- `GET /api/v1/admin/notifications/stats` — số pending, sent 24 giờ và dead;
- `GET /api/v1/admin/notifications/{deliveryId}` — metadata/error, không trả text/HTML body;
- `POST /api/v1/admin/notifications/{deliveryId}/retry` — chỉ đưa delivery `DEAD` về queue `PENDING`;
  worker vẫn là thành phần duy nhất thực hiện gửi SMTP.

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

Order đã có transactional integration outbox cho `PaymentSucceeded`,
`OrderConfirmed`, `OrderCancelled`, snapshot recipient từ JWT và publish contract
đã enrich. Ngày 2026-11-13, service-boundary E2E đã được verify bằng Kafka thật:
`OrderConfirmed` được persist `SENT`, Mailpit nhận đúng email; replay cùng
`eventId` vẫn chỉ có một row/một email. Failure drill với SMTP không khả dụng
chuyển `OrderCancelled` sang `DEAD` và publish đúng envelope vào Kafka DLT.

Trạng thái `DONE` ở đây áp dụng cho Notification Service và contract boundary;
full checkout xuyên Order, Inventory, Payment vẫn thuộc cross-service E2E riêng.
