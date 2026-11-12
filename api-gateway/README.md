# API Gateway

Reactive Spring Cloud Gateway used as the internal edge between the Next.js BFF
and Eshop services. It owns coarse-grained JWT authentication, CORS, rate limits,
correlation IDs and route policies. Business authorization remains enforced by
each downstream service as defense in depth.

## Current routes

| Gateway path | Upstream | Access |
|---|---|---|
| `GET/HEAD /api/v1/catalog/**` | Catalog Service | Public |
| `/api/v1/admin/products/**` | Catalog Service | `catalog-manager` or `eshop-admin` |
| `/api/v1/admin/brands/**` | Catalog Service | `catalog-manager` or `eshop-admin` |
| `/api/v1/admin/categories/**` | Catalog Service | `catalog-manager` or `eshop-admin` |
| `/api/v1/admin/catalog/**` | Catalog Service | `catalog-manager` or `eshop-admin` |
| `GET /api/v1/inventory/skus/{skuId}/availability` | Inventory Service | Public |
| `/api/v1/inventory/reservations/**` | Inventory Service | `order-manager` or `eshop-admin` |
| `/api/v1/admin/inventory/**` | Inventory Service | `inventory-manager` or `eshop-admin` |
| `/api/v1/cart`, `/api/v1/cart/**` | Cart Service | Authenticated user |
| `/api/v1/orders`, `/api/v1/orders/**` | Order Service | Authenticated user |
| `GET /api/v1/payments/vnpay/ipn` | Payment Service | Public; VNPay checksum verified downstream |
| `/api/v1/admin/payments/**` | Payment Service | `order-manager` or `eshop-admin` |

Authenticated tokens must have the configured issuer, valid signature and the
`api-gateway` audience. The same bearer token is forwarded so each service can
repeat authorization checks.

Every routed request uses Redis token-bucket limiting. The key is the immutable
JWT subject for authenticated requests and the direct remote IP for anonymous
requests. The default rate is 30 requests/second with a burst of 60. Requests
larger than 1 MiB are rejected before reaching a service.

`X-Correlation-ID` accepts only canonical UUID values. Missing or malformed
values are replaced and the effective value is returned in the response and
forwarded to the downstream service.

## Local dependencies

- Keycloak issuer at `http://localhost:8081/realms/eshop-dev`;
- Redis at `redis://localhost:6379`;
- Catalog Service at `http://localhost:8082`.
- Inventory Service at `http://localhost:8083`.
- Cart Service at `http://localhost:8084`.
- Order Service at `http://localhost:8085`.
- Payment Service at `http://localhost:8086`.

```bash
mvn -pl api-gateway -am verify
mvn -pl api-gateway spring-boot:run
```

## Configuration

| Environment variable | Default |
|---|---|
| `SERVER_PORT` | `8080` |
| `CATALOG_SERVICE_URI` | `http://localhost:8082` |
| `INVENTORY_SERVICE_URI` | `http://localhost:8083` |
| `CART_SERVICE_URI` | `http://localhost:8084` |
| `ORDER_SERVICE_URI` | `http://localhost:8085` |
| `PAYMENT_SERVICE_URI` | `http://localhost:8086` |
| `GATEWAY_REDIS_URL` | `redis://localhost:6379` |
| `KEYCLOAK_ISSUER_URI` | `http://localhost:8081/realms/eshop-dev` |
| `KEYCLOAK_JWK_SET_URI` | Keycloak realm certificate endpoint |
| `GATEWAY_REQUIRED_AUDIENCE` | `api-gateway` |
| `ESHOP_ALLOWED_ORIGINS` | `http://localhost:3000` |
| `GATEWAY_RATE_REPLENISH` | `30` |
| `GATEWAY_RATE_BURST` | `60` |

The Gateway does not store business data. Redis is used only for distributed
rate-limit buckets.
