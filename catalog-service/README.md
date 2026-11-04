# Catalog Service

Catalog là service CQRS đầu tiên của Eshop. Cấu trúc `command/query` bám theo
[service architecture conventions](../docs/04-service-architecture-conventions.md).
Service dùng Axon Framework embedded và PostgreSQL làm event store; không dùng
Axon Server hoặc AxonIQ Console trả phí.

## Phạm vi hiện tại

- command API tạo, cập nhật và đổi trạng thái Product;
- event-sourced `ProductAggregate` với các rule Product/SKU;
- PostgreSQL JPA event store và Flyway schema cho event, snapshot, token, saga và dead letter;
- PostgreSQL reservation bảo đảm slug và SKU duy nhất giữa nhiều Product aggregate;
- transactional outbox và Kafka relay với retry/backoff, poison event chuyển sang `DEAD`;
- MongoDB `product_views` làm read model denormalized;
- pooled streaming processor cập nhật projection, có kiểm tra aggregate version để replay an toàn;
- query API lấy danh sách, chi tiết theo id hoặc slug;
- Keycloak realm-role mapping, stateless bearer-token security và exact-origin CORS;
- Jackson 3 serialization cho command, event và message;
- unit, web, projection và application-context tests.

## API

- `POST /api/v1/admin/products`
- `PUT /api/v1/admin/products/{productId}`
- `PATCH /api/v1/admin/products/{productId}/status`
- `GET /api/v1/catalog/products?status=ACTIVE`
- `GET /api/v1/catalog/products/{productId}`
- `GET /api/v1/catalog/products/by-slug/{slug}`

Các endpoint ghi yêu cầu realm role `CATALOG_MANAGER` hoặc `ESHOP_ADMIN`. Endpoint
đọc catalog là public.

## Chạy local

Service yêu cầu PostgreSQL database `catalog`, MongoDB database `catalog_read` và
Keycloak realm `eshop-dev`.

```bash
mvn -pl catalog-service -am test
mvn -pl catalog-service spring-boot:run
```

Environment variables quan trọng:

- `CATALOG_DB_URL`, `CATALOG_DB_USERNAME`, `CATALOG_DB_PASSWORD`;
- `CATALOG_MONGODB_URI`;
- `KEYCLOAK_ISSUER_URI`, `KEYCLOAK_JWK_SET_URI`;
- `ESHOP_ALLOWED_ORIGINS`.
- `KAFKA_BOOTSTRAP_SERVERS`, `CATALOG_EVENTS_TOPIC`;
- `CATALOG_OUTBOX_RELAY_ENABLED=true` khi Kafka đã sẵn sàng.

## Kiểm tra chất lượng

```bash
mvn -pl catalog-service -am clean verify
```

Build bị chặn nếu line coverage dưới 80% hoặc branch coverage dưới 70%.

## Phần chưa thuộc slice hiện tại

- pagination/search và quản lý Brand/Category;
- integration test PostgreSQL + MongoDB thật bằng Testcontainers.
