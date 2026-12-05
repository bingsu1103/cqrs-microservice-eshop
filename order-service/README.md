# Order Service

CQRS/Event-Sourcing service that owns checkout, the Order aggregate, customer
order views and the Order–Inventory–Payment Saga. Axon Framework runs embedded;
the service does not use or require Axon Server.

## API

All endpoints require a Keycloak access token with the `api-gateway` audience.
Order ownership comes from JWT `sub`, never from request input.

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/v1/orders` | Validate Cart and place an idempotent order |
| `GET` | `/api/v1/orders?page=0&size=20` | List the authenticated customer's orders |
| `GET` | `/api/v1/orders/{orderId}` | Read one owned order |
| `POST` | `/api/v1/orders/{orderId}/cancel` | Start cancellation for one owned order |
| `POST` | `/api/v1/admin/orders/{orderId}/force-cancel` | Operator recovery for a stuck unpaid order |
| `POST` | `/api/v1/admin/orders/projections/rebuild` | Rebuild Mongo read model from the event store |

Create requires `Authorization`, `Idempotency-Key` and a shipping-address body.
Product, SKU, unit-price and quantity snapshots are taken from Cart Service's
server-side validation response; the browser cannot submit prices.

## Persistence

- PostgreSQL: Axon event/snapshot/token/Saga stores, idempotency keys, workflow
  outbox, integration inbox, notification recipient snapshot and notification
  outbox.
- MongoDB: denormalized `order_views` query model.
- Kafka: versioned workflow commands and Inventory/Payment result events when
  the optional relay/consumer flags are enabled.

## Local usage

```bash
docker compose -f compose.local.yml --profile events up -d --wait
mvn -pl order-service verify
mvn -pl order-service spring-boot:run
```

| Environment variable | Default |
|---|---|
| `SERVER_PORT` | `8085` |
| `ORDER_DB_URL` | `jdbc:postgresql://localhost:5434/orders` |
| `ORDER_MONGODB_URI` | `mongodb://localhost:27017/order_read` |
| `CART_SERVICE_URI` | `http://localhost:8084` |
| `DOWNSTREAM_CONNECT_TIMEOUT` / `DOWNSTREAM_READ_TIMEOUT` | `2s` / `5s` |
| `KEYCLOAK_ISSUER_URI` | `http://localhost:8081/realms/eshop-dev` |
| `ORDER_REQUIRED_AUDIENCE` | `api-gateway` |
| `ORDER_WORKFLOW_RELAY_ENABLED` | `false` |
| `ORDER_EVENT_CONSUMER_ENABLED` | `false` |
| `ORDER_NOTIFICATION_RELAY_ENABLED` | `false` |
| `ORDER_TIMEOUT_ENABLED` | `false` |
| `ORDER_TIMEOUT_FIXED_DELAY` | `60000` ms |
| `ORDER_STOCK_RESERVATION_TIMEOUT` | `PT5M` |
| `ORDER_PAYMENT_START_TIMEOUT` | `PT5M` |
| `ORDER_PAYMENT_COMPLETION_TIMEOUT` | `PT15M` |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` |

Keep Kafka flags disabled until their corresponding consumers are running. A
published command/event is at-least-once; participants use the envelope ID as
their inbox/idempotency key. The notification relay publishes enriched
`PaymentSucceeded`, `OrderConfirmed` and `OrderCancelled` events to
`eshop.order.events.v1`.

The checkout Cart validation call has a dedicated circuit breaker and one retry for transient
transport/5xx failures. Client/business rejection and empty authoritative responses are not
blindly retried.

## Timeout và manual recovery

Khi `ORDER_TIMEOUT_ENABLED=true`, scheduler đọc Mongo projection theo `status + updatedAt` và gửi
`StartOrderCancellationCommand` cho các state `PENDING`, `STOCK_RESERVED`, `PAYMENT_PENDING` đã
quá hạn. Vì nguồn deadline nằm trong persistent projection và command handler idempotent, service
restart hoặc nhiều lần polling không làm mất timeout hay tạo transition trùng.

Nếu cần xử lý ngay, `ORDER_MANAGER`/`ESHOP_ADMIN` gọi:

```http
POST /api/v1/admin/orders/{orderId}/force-cancel
Content-Type: application/json

{"reason":"Inventory participant unavailable"}
```

Endpoint chỉ cho phép order chưa thanh toán đang xử lý. Order `PAID`, `CONFIRMED`, `REFUNDED` hoặc
`PAYMENT_RECOVERY_REQUIRED` phải đi qua refund/financial recovery, không được force-cancel.

## Projection rebuild

Admin rebuild khóa để chỉ chạy một job, dừng processor `order-projection`, chụp Axon head token rồi
replay event store vào `order_views_shadow_*`. Sau khi tạo index, MongoDB rename collection live
sang backup và shadow sang live. Nếu rename thất bại, backup được phục hồi; processor luôn được
khởi động lại. Event phát sinh sau head token được processor xử lý khi resume.

Rebuild hiện là thao tác maintenance cho một Order Service replica. Trước khi gọi endpoint, scale
Order Service về một replica; local rebuild lock và processor shutdown chưa phải distributed lock
cho nhiều replica cùng chạy.
