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
- query API lấy danh sách có phân trang, search, filter giá/brand/category và sort;
- public query bắt buộc chỉ trả Product/Brand/Category `ACTIVE`; admin query được xem mọi trạng thái;
- Brand và Category có aggregate/event stream, Mongo projection, slug reservation và lifecycle riêng;
- Product chỉ nhận Brand/Category tồn tại và `ACTIVE`; bảng command-side taxonomy state được cập nhật cùng transaction với event/outbox nên validation không phụ thuộc Mongo eventual consistency;
- media upload bằng pre-signed URL (JPEG/PNG/WebP, tối đa 10 MB, hết hạn 10 phút) và media metadata trong Product event stream/projection;
- Keycloak realm-role mapping, stateless bearer-token security và exact-origin CORS;
- Jackson 3 serialization cho command, event và message;
- unit, web, projection và application-context tests.
- Testcontainers end-to-end với PostgreSQL 16, MongoDB 7 và Kafka thật;
- PostgreSQL `BYTEA` dialect cho Axon `@Lob`, tránh OID large-object leak khi token được cập nhật.
- admin shadow rebuild: dừng pooled processors, replay event store, tạo index, atomic collection swap có rollback rồi resume.
- S3 integration test tạo bucket, PUT bằng pre-signed URL thật và xác minh object metadata.

## API

- `POST /api/v1/admin/products`
- `PUT /api/v1/admin/products/{productId}`
- `PATCH /api/v1/admin/products/{productId}/status`
- `GET /api/v1/catalog/products?brandId=&categoryId=&minPrice=&maxPrice=&keyword=&page=0&size=20&sort=UPDATED_DESC`
- `GET /api/v1/catalog/products/{productId}`
- `GET /api/v1/catalog/products/by-slug/{slug}`
- `GET /api/v1/catalog/brands`, `GET /api/v1/catalog/brands/{slug}`
- `GET /api/v1/catalog/categories`, `GET /api/v1/catalog/categories/{slug}`
- `POST|PUT|PATCH /api/v1/admin/brands/**`
- `POST|PUT|PATCH /api/v1/admin/categories/**`
- `POST /api/v1/admin/products/{productId}/media/upload-url`, `PUT /api/v1/admin/products/{productId}/media`
- `GET /api/v1/admin/catalog/products`, `GET /api/v1/admin/brands`, `GET /api/v1/admin/categories`
- `POST /api/v1/admin/catalog/projections/rebuild`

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
- local MinIO: `CATALOG_MEDIA_ENDPOINT`, `CATALOG_MEDIA_BUCKET`, `CATALOG_MEDIA_ACCESS_KEY`, `CATALOG_MEDIA_SECRET_KEY`;
- AWS S3: đặt `CATALOG_MEDIA_ENDPOINT` rỗng, cấu hình region/bucket và dùng IAM role/default AWS credential chain.

## Kiểm tra chất lượng

```bash
mvn -pl catalog-service -am clean verify
```

Build bị chặn nếu line coverage dưới 80% hoặc branch coverage dưới 70%.
