# Master plan — Technology Eshop

## 1. Mục tiêu

Xây dựng một sản phẩm portfolio có thể vận hành thực tế ở quy mô nhỏ, thể hiện đúng các năng lực:

- domain-driven microservices, nhưng không tách service quá vụn;
- CQRS có mục đích, chỉ áp dụng nơi read/write khác biệt rõ;
- transaction cục bộ ACID và Saga cho transaction phân tán;
- authentication/authorization bằng OIDC;
- event-driven integration có idempotency và khả năng phục hồi;
- CI quality gate và CD GitOps tách biệt `dev`/`prod`;
- quan sát được request, event và Saga xuyên suốt hệ thống.

Sản phẩm bán chuột, bàn phím, màn hình và phụ kiện. Phiên bản đầu phục vụ một cửa hàng, một kho logic, một loại tiền tệ VND và không xây marketplace/multi-vendor.

## 2. Nguyên tắc kiểm soát độ phức tạp

1. Mỗi service sở hữu dữ liệu riêng; không đọc trực tiếp schema của service khác.
2. PostgreSQL là nguồn dữ liệu ghi và nguồn sự thật nghiệp vụ. MongoDB là read model có thể rebuild.
3. CQRS/Event Sourcing chỉ dùng cho Catalog và Order. Inventory, Payment, Cart và Notification dùng MVC/service-layer thông thường.
4. Kafka mang integration event giữa các bounded context. Không dùng Kafka làm database.
5. Catalog/Order dùng Axon Framework 4 embedded theo cấu trúc `command/query`; Saga state và event store lưu PostgreSQL. Không dùng Axon Server theo [ADR-001](adr/ADR-001-axon-production-strategy.md).
6. Giao dịch ACID chỉ nằm trong một service. Giao dịch xuyên service dùng Saga + compensation, không dùng distributed 2PC.
7. Mọi consumer phải idempotent; mọi event quan trọng phát từ transactional outbox.
8. Bắt đầu với số service nhỏ, chỉ tách thêm khi có ownership hoặc scaling reason rõ ràng.

## 3. Phạm vi MVP

### Khách hàng

- đăng ký/đăng nhập/đăng xuất, reset password và quản lý phiên qua Keycloak;
- duyệt danh mục, lọc theo hãng/loại/giá/thuộc tính và tìm kiếm cơ bản;
- xem tồn kho khả dụng;
- quản lý giỏ hàng;
- tạo đơn, nhập địa chỉ nhận hàng, chọn phương thức thanh toán;
- theo dõi trạng thái đơn và xem lịch sử đơn;
- nhận email xác nhận đơn/thanh toán.

### Quản trị viên

- CRUD sản phẩm, category, brand, SKU, giá và ảnh;
- nhập/điều chỉnh tồn kho có audit trail;
- xem đơn hàng, trạng thái payment và Saga;
- chủ động hủy đơn trong các trạng thái cho phép;
- xem dashboard kỹ thuật bằng Grafana; business dashboard đơn giản có thể đến sau MVP.

### Không thuộc MVP

- marketplace, nhiều seller, nhiều kho vật lý;
- recommendation ML, loyalty, coupon engine phức tạp;
- split shipment, partial refund, subscription;
- Elasticsearch/OpenSearch (Mongo text/index đủ cho MVP);
- multi-region/high availability production thật.

## 4. Các quyết định kiến trúc chính

| Quyết định | Chọn | Lý do |
|---|---|---|
| Repository | Monorepo | Dễ đồng bộ contract, CI và portfolio cá nhân |
| API public | REST/JSON qua API Gateway/BFF | Dễ debug và phù hợp Next.js |
| Giao tiếp sync | REST nội bộ, timeout ngắn | Chỉ dùng cho query cần phản hồi tức thời |
| Giao tiếp async | Kafka + schema JSON/Avro có version | Tách service, retry và replay |
| Auth | Keycloak OIDC Authorization Code + PKCE | Không tự lưu password/token logic |
| Session web | BFF cookie session | Token không xuất hiện trong browser storage |
| Write DB | PostgreSQL database/schema riêng theo service | Constraint, transaction và audit tốt |
| Read model | MongoDB | Document denormalized cho catalog/order view |
| Cache/cart | Redis | TTL, atomic operation và session-like workload |
| File | S3, local MinIO khi dev | Object storage chuẩn, signed URL |
| Migration | Flyway | Schema có version, chạy có kiểm soát |
| CQRS framework | Axon Framework 4 embedded | Command/Query Bus, Event Sourcing và Saga; không dùng Axon Server |
| Mapping | JPA/Hibernate + jOOQ tùy read query; MapStruct | ORM/parameter binding, mapping rõ ràng |
| Resilience | Resilience4j | Timeout, retry có giới hạn, circuit breaker |
| Observability | Micrometer + OpenTelemetry | Metrics, trace correlation |

### Chính sách resilience đã chốt

- Gateway và từng caller đồng bộ dùng circuit breaker riêng theo downstream; không dùng một breaker toàn hệ thống.
- Retry tối đa một lần chỉ áp dụng cho Catalog/Inventory GET và Cart validation chỉ đọc; HTTP 4xx/business rejection không retry.
- Payment provider sale/refund không tự retry khi response chưa chắc chắn; dùng provider request key, persisted state và reconciliation.
- Braintree tắt luôn transparent POST replay của JDK; provider 4xx/not-found không được tính là outage để tránh mở circuit sai.
- SMTP giữ retry bền vững trong database/DLT; Kafka giữ outbox/inbox retry riêng, không chồng generic retry.
- REST/JSON và Kafka vẫn là transport chuẩn của MVP; không migrate gRPC khi chưa có benchmark chứng minh REST là bottleneck.

## 5. Trình tự delivery bắt buộc

```mermaid
flowchart LR
    A[Đặc tả và ADR] --> B[Modular skeleton + contracts]
    B --> C[Identity + Catalog]
    C --> D[Inventory + Cart]
    D --> E[Order + Payment Saga]
    E --> F[Projection + Notification]
    F --> G[Hardening + E2E]
    G --> H[Container release]
    H --> I[K3s base platform]
    I --> J[Jenkins CI]
    J --> K[Argo CD GitOps dev]
    K --> L[Promotion production]
```

Không dựng full K3s/Istio trước khi software phase đạt các exit criteria: luồng checkout chạy ổn định local, contract được version, test tự động đủ gate, image build reproducible và không còn quyết định lớn về service boundary.

## 6. Definition of Done cấp dự án

- happy path và các failure path chính của Order Saga có integration test;
- không có token trong `localStorage`/`sessionStorage`;
- không ghép chuỗi SQL từ input; query động dùng criteria/specification/parameter binding;
- mutation quan trọng dùng `@Transactional`, optimistic locking và idempotency key;
- event có `eventId`, `eventType`, `eventVersion`, `occurredAt`, `correlationId`, `causationId`;
- read model có thể rebuild và chấp nhận eventual consistency được hiển thị rõ;
- CI chặn merge khi test, coverage, static analysis, dependency/container scan thất bại;
- Argo CD là bên duy nhất deploy application vào `eshop-dev` và `eshop-prod`;
- Grafana truy vết được HTTP request → command → event → Saga theo correlation ID;
- runbook có backup/restore, rollback, secret rotation và xử lý Kafka consumer lag.
