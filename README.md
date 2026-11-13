# CQRS Microservice Eshop

Blueprint cho một cửa hàng thiết bị công nghệ (chuột, bàn phím, màn hình, phụ kiện), xây bằng Spring Boot, Next.js, PostgreSQL, MongoDB, Kafka, Keycloak và triển khai GitOps lên K3s.

## Tài liệu thiết kế

1. [Master plan](docs/00-master-plan.md) — phạm vi, nguyên tắc và lộ trình tổng thể.
2. [Software design](docs/01-software-design.md) — nghiệp vụ, service boundary, CQRS, Saga, bảo mật, database và cây thư mục.
3. [Service architecture conventions](docs/04-service-architecture-conventions.md) — template CQRS `command/query`, template MVC và data flow bắt buộc.
4. [Infrastructure design](docs/02-infrastructure-design.md) — K3s, Istio, Jenkins, Argo CD, Docker Hub, S3 và observability.
5. [Delivery backlog](docs/03-delivery-backlog.md) — các phase, đầu ra và tiêu chí hoàn thành.
6. [Software release readiness](docs/software-release-readiness.md) — automated gate, tracing và sandbox-only evidence còn cần.
7. [Frontend implementation plan](docs/frontend-implementation-plan.md) — Next.js, TanStack Query, API modules, cache, validation, forms, SEO, protected routes và quy trình chuẩn hóa output Stitch.

## Thứ tự thực hiện

Phần mềm được hoàn thiện và kiểm thử bằng môi trường local trước. Chỉ sau khi API contract, luồng đặt hàng và các quality gate ổn định mới triển khai hạ tầng K3s/GitOps. Docker Compose phục vụ development không được xem là phase infrastructure production.

## Chạy local

`compose.local.yml` khởi động PostgreSQL cho Catalog/Inventory/Order/Payment/Notification,
MongoDB, Redis, Keycloak và Mailpit SMTP sandbox. Kafka là profile tùy chọn vì các
consumer/outbox relay mặc định đang tắt.

```bash
docker compose -f compose.local.yml up -d --wait
# Có thêm Kafka:
docker compose -f compose.local.yml --profile events up -d --wait
```

Sau khi dependencies healthy, chạy các process backend ở bảy terminal. Payment mặc định dùng
Braintree Sandbox; lấy ba credential trong sandbox dashboard và chỉ đặt ở local environment,
không commit chúng:

```bash
CATALOG_DB_URL=jdbc:postgresql://localhost:55432/catalog \
mvn -pl catalog-service spring-boot:run
mvn -pl inventory-service spring-boot:run
mvn -pl cart-service spring-boot:run
ORDER_WORKFLOW_RELAY_ENABLED=true \
ORDER_EVENT_CONSUMER_ENABLED=true \
ORDER_NOTIFICATION_RELAY_ENABLED=true \
mvn -pl order-service spring-boot:run
PAYMENT_PROVIDER=BRAINTREE \
BRAINTREE_ENVIRONMENT=SANDBOX \
BRAINTREE_MERCHANT_ID=your-sandbox-merchant-id \
BRAINTREE_PUBLIC_KEY=your-sandbox-public-key \
BRAINTREE_PRIVATE_KEY=your-sandbox-private-key \
PAYMENT_COMMAND_CONSUMER_ENABLED=true \
PAYMENT_OUTBOX_RELAY_ENABLED=true \
mvn -pl payment-service spring-boot:run
NOTIFICATION_CONSUMER_ENABLED=true \
NOTIFICATION_WORKER_ENABLED=true \
mvn -pl notification-service spring-boot:run
mvn -pl api-gateway spring-boot:run
```

Các cổng mặc định của application là Gateway `8080`, Keycloak `8081`, Catalog `8082`,
Inventory `8083`, Cart `8084`, Order `8085`, Payment `8086` và Notification `8087`.

Chạy UI/BFF ở terminal thứ tám:

```bash
APP_BASE_URL=http://localhost:3000 \
API_GATEWAY_URL=http://localhost:8080 \
KEYCLOAK_ISSUER=http://localhost:8081/realms/eshop-dev \
KEYCLOAK_CLIENT_ID=storefront-bff \
KEYCLOAK_CLIENT_SECRET=storefront-local-only-secret \
REDIS_URL=redis://localhost:6379 \
SESSION_SECRET=local-session-secret-must-have-at-least-32-characters \
npm run web:dev
```

Mở `http://localhost:3000` và đăng nhập bằng tài khoản local-only
`demo-admin` / `demo-admin-local-only`. Các credential này chỉ dành cho môi
trường development, không được sử dụng ở dev/prod cluster.

Khi Order phát `PaymentPending`, mở `paymentUrl` để vào trang Hosted Fields. Dữ liệu thẻ test
đi thẳng từ iframe đến Braintree; backend chỉ nhận payment method nonce. VNPay adapter vẫn còn
trong source và có thể bật lại bằng `PAYMENT_PROVIDER=VNPAY`, nhưng không phải provider demo mặc định.
Email demo không ra Internet; mở Mailpit tại `http://localhost:8025` để xem inbox sandbox.

Chạy toàn bộ automated software gate (Docker/Testcontainers + backend coverage + frontend verify):

```bash
./scripts/verify-software.sh
```

Gate backend bao gồm system test Order–Inventory–Payment qua Kafka/PostgreSQL/MongoDB thật. Phần
Braintree Sandbox bằng credential thật hiện được ghi rõ `BLOCKED / NOT DONE` trong
`docs/software-release-readiness.md`; test double ở provider boundary không được tính là sandbox E2E.

Dừng dependencies nhưng giữ data bằng:

```bash
docker compose -f compose.local.yml down
```
