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

Create requires `Authorization`, `Idempotency-Key` and a shipping-address body.
Product, SKU, unit-price and quantity snapshots are taken from Cart Service's
server-side validation response; the browser cannot submit prices.

## Persistence

- PostgreSQL: Axon event/snapshot/token/Saga stores, idempotency keys, workflow
  outbox and integration inbox.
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
| `KEYCLOAK_ISSUER_URI` | `http://localhost:8081/realms/eshop-dev` |
| `ORDER_REQUIRED_AUDIENCE` | `api-gateway` |
| `ORDER_WORKFLOW_RELAY_ENABLED` | `false` |
| `ORDER_EVENT_CONSUMER_ENABLED` | `false` |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` |

Keep the two Kafka flags disabled until the corresponding Inventory and Payment
command consumers are running. A published command is at-least-once; participant
services must use `commandId` as their inbox/idempotency key.
