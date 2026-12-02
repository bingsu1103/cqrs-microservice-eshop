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

Khởi động Eureka Discovery Server ở một terminal:

```bash
mvn -pl discovery-server spring-boot:run
```

Mở dashboard tại <http://localhost:8761>. Khi hạ tầng và Eureka đã chạy, khởi động bảy
application dưới đây, mỗi lệnh ở một terminal. Dùng Compose profile `events` với nhóm
cấu hình bật Kafka trong ví dụ. Payment mặc định dùng Braintree Sandbox. Đặt credential
sandbox trong biến môi trường local.

```bash
CATALOG_DB_URL=jdbc:postgresql://localhost:55432/catalog \
mvn -pl catalog-service spring-boot:run -Dspring-boot.run.profiles=eureka
mvn -pl inventory-service spring-boot:run -Dspring-boot.run.profiles=eureka
mvn -pl cart-service spring-boot:run -Dspring-boot.run.profiles=eureka
ORDER_WORKFLOW_RELAY_ENABLED=true \
ORDER_EVENT_CONSUMER_ENABLED=true \
ORDER_NOTIFICATION_RELAY_ENABLED=true \
mvn -pl order-service spring-boot:run -Dspring-boot.run.profiles=eureka
PAYMENT_PROVIDER=BRAINTREE \
BRAINTREE_ENVIRONMENT=SANDBOX \
BRAINTREE_MERCHANT_ID=your-sandbox-merchant-id \
BRAINTREE_PUBLIC_KEY=your-sandbox-public-key \
BRAINTREE_PRIVATE_KEY=your-sandbox-private-key \
PAYMENT_COMMAND_CONSUMER_ENABLED=true \
PAYMENT_OUTBOX_RELAY_ENABLED=true \
mvn -pl payment-service spring-boot:run -Dspring-boot.run.profiles=eureka
NOTIFICATION_CONSUMER_ENABLED=true \
NOTIFICATION_WORKER_ENABLED=true \
mvn -pl notification-service spring-boot:run -Dspring-boot.run.profiles=eureka
mvn -pl api-gateway spring-boot:run -Dspring-boot.run.profiles=eureka
```

Các cổng mặc định của application là Gateway `8080`, Keycloak `8081`, Catalog `8082`,
Inventory `8083`, Cart `8084`, Order `8085`, Payment `8086` và Notification `8087`.

Kiểm tra service discovery sau khi các client đăng ký và Gateway làm mới registry:

```bash
curl -fsS -H 'Accept: application/json' http://localhost:8761/eureka/apps
curl -fsS http://localhost:8080/api/v1/catalog/products
```

Registry sẽ có Gateway và sáu domain service. Có thể chạy thêm Catalog với
`SERVER_PORT=8182` và cùng cấu hình database để xem hai instance dưới `CATALOG-SERVICE`.
Gateway chọn instance qua Spring Cloud LoadBalancer khi xử lý route Catalog.
Khi vừa khởi động, route có thể trả `503` trong lúc Gateway chờ đồng bộ registry.
`EUREKA_DEFAULT_ZONE` cấu hình URL registry nếu thay đổi vị trí. Eureka mặc định bind
loopback cho local. Nếu chạy từ host/container khác, đặt `DISCOVERY_BIND_ADDRESS` trên
server và cấu hình `eureka.instance.hostname` trên client theo địa chỉ mà các peer gọi được.

Để chạy chế độ URL trực tiếp, bỏ `-Dspring-boot.run.profiles=eureka` ở cả bảy lệnh. Chế
độ này dùng URL local hoặc biến `*_SERVICE_URI` và có thể chạy độc lập với registry.
Xem [cách Gateway định tuyến](docs/services/api-gateway-explain.md#16-service-discovery-và-biến-môi-trường).

Chạy UI/BFF ở một terminal riêng:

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
