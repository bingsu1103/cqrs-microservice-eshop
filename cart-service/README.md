# Cart Service

Spring Boot MVC service that owns authenticated shopping carts in Redis. A cart
stores a product/SKU snapshot for display, but Catalog and Inventory remain the
sources of truth and are revalidated before checkout.

## API

All `/api/v1/cart` endpoints require a Keycloak access token whose audience
contains `api-gateway`. Cart ownership is always taken from JWT `sub`.

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/api/v1/cart` | Read the current user's cart |
| `POST` | `/api/v1/cart/items` | Add a Catalog SKU after stock validation |
| `PUT` | `/api/v1/cart/items/{skuId}` | Replace an item's quantity |
| `DELETE` | `/api/v1/cart/items/{skuId}` | Remove one item |
| `DELETE` | `/api/v1/cart` | Clear the cart |
| `POST` | `/api/v1/cart/validate` | Revalidate price, product, SKU and stock for checkout |

## Local usage

Redis, Keycloak, Catalog and Inventory must be running.

```bash
mvn -pl cart-service verify
mvn -pl cart-service spring-boot:run
```

| Environment variable | Default |
|---|---|
| `SERVER_PORT` | `8084` |
| `CART_REDIS_URL` | `redis://localhost:6379` |
| `CATALOG_SERVICE_URI` | `http://localhost:8082` |
| `INVENTORY_SERVICE_URI` | `http://localhost:8083` |
| `DOWNSTREAM_CONNECT_TIMEOUT` / `DOWNSTREAM_READ_TIMEOUT` | `2s` / `5s` |
| `KEYCLOAK_ISSUER_URI` | `http://localhost:8081/realms/eshop-dev` |
| `CART_REQUIRED_AUDIENCE` | `api-gateway` |
| `CART_TTL` | `P30D` |
| `CART_MAX_DISTINCT_ITEMS` | `50` |
| `CART_MAX_QUANTITY_PER_ITEM` | `99` |
| `CART_MUTATION_RETRIES` | `10` |

Redis writes use an atomic compare-and-set Lua script. The Redis key contains a
SHA-256 digest of the JWT subject rather than the raw identity.

Catalog and Inventory reads use separate circuit breakers and retry one time only for transient
dependency-unavailable failures. Product/SKU 404 and other business failures are not retried.
