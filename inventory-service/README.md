# Inventory Service

Spring Boot MVC/service-layer service that owns authoritative stock, reservations
and the immutable stock ledger. PostgreSQL is the only source of truth.

## Architecture

```text
HTTP Controller
      ↓
InventoryService (@Transactional)
      ↓
Domain entities and invariant checks
      ↓
Spring Data JPA repositories
      ↓
PostgreSQL: inventory_items, stock_reservations, stock_ledger,
            inventory_outbox, inventory_command_inbox
```

This service intentionally does not use CQRS, MongoDB or Axon. Stock mutations
need a small, strongly consistent PostgreSQL transaction boundary.

## Business invariants

- `available = on_hand - reserved`;
- `on_hand >= 0`;
- `0 <= reserved <= on_hand`;
- adjustment cannot reduce on-hand below reserved stock;
- one reservation exists for each `(order_id, sku_id)`;
- repeat reserve with the same order/SKU/quantity returns the same reservation;
- repeat reserve with a different quantity returns HTTP 409;
- release and confirm are idempotent;
- confirmed reservations cannot be released;
- released reservations cannot be confirmed;
- every stock mutation appends an immutable ledger row and outbox event.
- a workflow command ID is processed at most once through the durable inbox.

The mutation transaction locks the inventory row with `PESSIMISTIC_WRITE`.
Concurrent requests for the same SKU are serialized by PostgreSQL, preventing
overselling. Entities also have `@Version` as an additional stale-write guard.

Adjustment idempotency uses `Idempotency-Key` plus a PostgreSQL transaction-level
advisory lock. This remains safe when multiple service replicas receive the same
key concurrently.

## APIs

| Method | Endpoint | Required authority | Purpose |
|---|---|---|---|
| `GET` | `/api/v1/inventory/skus/{skuId}/availability` | Public | Current authoritative quantities |
| `POST` | `/api/v1/admin/inventory/adjustments` | `inventory-manager`, `eshop-admin` | Add or remove on-hand stock |
| `GET` | `/api/v1/admin/inventory/skus/{skuId}/ledger` | `inventory-manager`, `eshop-admin` | Read immutable audit history |
| `POST` | `/api/v1/inventory/reservations` | `order-manager`, `eshop-admin` | Reserve one SKU for an order |
| `GET` | `/api/v1/inventory/reservations/{orderId}/{skuId}` | `order-manager`, `eshop-admin` | Read reservation state |
| `POST` | `/api/v1/inventory/reservations/{orderId}/{skuId}/release` | `order-manager`, `eshop-admin` | Release active reservation |
| `POST` | `/api/v1/inventory/reservations/{orderId}/{skuId}/confirm` | `order-manager`, `eshop-admin` | Deduct confirmed stock |

Adjustment example:

```http
POST /api/v1/admin/inventory/adjustments
Authorization: Bearer <access-token>
Idempotency-Key: receiving-note-2026-001
X-Correlation-ID: 3e5ff77b-b988-4120-947d-c159bd1af532
Content-Type: application/json

{
  "skuId": "6e0daf58-6353-40f4-9bba-5dbef1a410b4",
  "delta": 20,
  "reason": "Initial warehouse receipt"
}
```

Reservation example:

```json
{
  "orderId": "18b997e3-5ee4-49fd-a0d0-0763f07ef568",
  "skuId": "6e0daf58-6353-40f4-9bba-5dbef1a410b4",
  "quantity": 2
}
```

## Reservation lifecycle

```text
              reserve
                 ↓
              ACTIVE
              /    \
       release      confirm
          ↓            ↓
      RELEASED      CONFIRMED
```

Reservations expire after 15 minutes by default. The scheduled expiry job calls
the same transactional release use case, so expiry and manual release share the
same locking, idempotency, ledger and outbox behavior.

## Transactional outbox

Successful operations append versioned events in the same PostgreSQL transaction:

- `StockAdjusted`;
- `StockReserved`;
- `StockReleased`;
- `StockConfirmed`.

The optional relay publishes JSON events to `eshop.inventory.events.v1` after
commit. It retries with exponential backoff and moves an event to `DEAD` after 10
failed attempts. The relay is disabled by default for local runs without Kafka.

## Order Saga participant

When `INVENTORY_COMMAND_CONSUMER_ENABLED=true`, the Kafka consumer receives
version-1 commands from `eshop.inventory.commands.v1`:

| Command | Transactional action | Result event |
|---|---|---|
| `RESERVE_STOCK` | Reserve all order lines; compensate only reservations created by this batch when a line fails | `StockReservationCompleted` or `StockReservationRejected` |
| `CONFIRM_STOCK` | Confirm every reservation belonging to the order | `StockConfirmationCompleted` |
| `RELEASE_STOCK` | Release every reservation belonging to the order | `StockReleaseCompleted` |

The participant validates the envelope and SKU list, stores `commandId` in
`inventory_command_inbox`, and writes the result event to `inventory_outbox` in
the same PostgreSQL transaction. Redelivery therefore does not repeat stock
side effects. Granular audit events (`StockReserved`, `StockReleased`, and so on)
remain separate from the order-level completion events consumed by Order Service.

## Security

- stateless OAuth2 Resource Server;
- Keycloak issuer, signature, time and `api-gateway` audience validation;
- exact CORS origin allowlist;
- Keycloak realm roles mapped to `ROLE_*` authorities;
- 401/403 use `application/problem+json`;
- correlation ID is included in security and business errors;
- ORM parameter binding is used; no SQL is assembled from request input.

## Local configuration

| Environment variable | Default |
|---|---|
| `SERVER_PORT` | `8083` |
| `INVENTORY_DB_URL` | `jdbc:postgresql://localhost:5433/inventory` |
| `INVENTORY_DB_USERNAME` | `inventory` |
| `INVENTORY_DB_PASSWORD` | local-only placeholder |
| `KEYCLOAK_ISSUER_URI` | `http://localhost:8081/realms/eshop-dev` |
| `KEYCLOAK_JWK_SET_URI` | realm certificate endpoint |
| `INVENTORY_REQUIRED_AUDIENCE` | `api-gateway` |
| `INVENTORY_RESERVATION_TTL` | `PT15M` |
| `INVENTORY_EXPIRY_FIXED_DELAY` | `60000` ms |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` |
| `INVENTORY_COMMAND_CONSUMER_ENABLED` | `false` |
| `INVENTORY_COMMANDS_TOPIC` | `eshop.inventory.commands.v1` |
| `INVENTORY_COMMAND_GROUP_ID` | `inventory-service-v1` |
| `INVENTORY_OUTBOX_RELAY_ENABLED` | `false` |

## Verification

```bash
mvn -pl inventory-service verify
```

The suite uses PostgreSQL 17 Testcontainers and includes concurrent reservation
tests. The verified scenario starts with 10 units and sends 20 simultaneous
one-unit reservations: exactly 10 succeed, 10 receive insufficient stock, and
the final available quantity is zero without overselling.

Current local quality result (Docker socket unavailable):

- 39 tests pass and 5 PostgreSQL Testcontainers tests are skipped;
- line coverage: 93.98% (453/482); branch coverage: 80.36% (135/168);
- unit tests cover workflow validation, inbox replay, batch success/rejection,
  compensation, completion events and consumer deserialization;
- the container suite additionally covers Flyway/schema validation, concurrent
  no-oversell, duplicate reserve and transactional batch compensation when
  Docker is available.
