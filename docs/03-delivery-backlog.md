# Delivery backlog

Mốc thời gian dưới đây là ước lượng cho một người làm part-time. Dùng outcome/exit criteria để điều khiển tiến độ, không chạy theo số tuần nếu chất lượng chưa đạt.

## Phase 0 — Discovery và architecture baseline (1 tuần)

### Công việc

- viết user journey và acceptance criteria cho browse → cart → checkout → payment → confirmation;
- chốt MVP/non-goals và glossary: Product, SKU, available stock, reservation, order, payment;
- tạo ADR cho monorepo, service boundary, PostgreSQL source-of-truth, CQRS scope, Saga orchestration, BFF auth;
- định nghĩa error format, pagination, money/time/ID conventions;
- tạo threat model và data classification tối thiểu;
- draft OpenAPI/event schemas trước khi code.

### Exit criteria

- không còn service nào có ownership dữ liệu chồng lấn;
- happy path và ít nhất 6 failure paths của checkout được duyệt;
- xác nhận CQRS convention và ADR-001: Axon Framework 4 embedded, PostgreSQL event store, không Axon Server;
- backlog được chia vertical slice, không chia kiểu “làm hết database rồi làm hết API”.

## Phase 1 — Engineering foundation (1–2 tuần)

### Công việc

- tạo Maven multi-module/BOM và Next.js workspace;
- tạo hai Spring Boot template: CQRS `command/query` và MVC `controller/service/domain/repository`;
- chạy compatibility spike Axon Framework 4 + Spring Boot + JPA event store, verify không kết nối Axon Server;
- chuẩn hóa structured logging, correlation ID, Problem Details;
- Docker Compose local: PostgreSQL, MongoDB, Redis, Kafka, Keycloak, Mailpit và MinIO;
- Flyway, Testcontainers, OpenAPI generation/validation;
- local OIDC realm/client/roles bằng import có version;
- formatter/lint/test/coverage commands chạy một lệnh;
- base CI script chạy được local trước khi đưa vào Jenkins.

### Exit criteria

- clean clone có thể khởi động local theo README;
- sample secured endpoint phân biệt 401/403 đúng;
- test container chạy reproducible;
- không có secret thật trong Git.

## Phase 2 — Identity, storefront shell và Catalog vertical slice (2–3 tuần)

### Công việc

- Next.js BFF login/logout/callback/session cookie;
- Catalog `CommandController` → `CommandGateway` → Aggregate → domain event;
- PostgreSQL Axon JPA event store + Flyway/schema validation;
- `@EventHandler` → Mongo projection; outbox → Kafka cho integration event;
- `QueryController` → `QueryGateway` → `@QueryHandler` → Mongo;
- catalog list/detail/filter UI;
- upload ảnh qua MinIO/S3 adapter và pre-signed URL;
- role/ownership tests, CORS/CSRF/cookie/header tests.

### Exit criteria

- admin tạo/sửa product/SKU và customer đọc projection;
- restart/replay phục hồi đúng Aggregate từ PostgreSQL event store;
- projection duplicate/retry không tạo document sai;
- rebuild read model đã được thử;
- token không xuất hiện ở browser storage/network response không cần thiết.

## Phase 3 — Inventory và Cart (2 tuần)

### Công việc

- inventory adjustment + ledger + optimistic locking;
- reserve/release/confirm operations idempotent;
- cart Redis với TTL và customer ownership;
- authoritative price/stock revalidation contract cho checkout;
- concurrent reservation integration tests.

### Exit criteria

- không oversell trong concurrency test đã định;
- duplicate reserve/release trả kết quả ổn định;
- cart không làm nguồn sự thật về giá hoặc tồn kho.

## Phase 4 — Order, Payment và Saga (3–4 tuần)

### Công việc

- Order aggregate/state machine, order snapshot, idempotent checkout;
- Order Aggregate/Event Sourcing và Axon Saga persistence trong PostgreSQL;
- Payment adapter + Braintree Sandbox ngay từ implementation đầu tiên; dùng Hosted Fields và
  test qua mock port, không đưa fake provider vào runtime. Giữ VNPay thành adapter tùy chọn;
- verify/idempotent webhook;
- transactional outbox/inbox ở mọi participant;
- compensation, timeout và manual recovery command;
- order Mongo projection và customer/admin UI.

### Test matrix bắt buộc

1. reserve → payment → confirm thành công;
2. insufficient stock;
3. payment rejected;
4. payment timeout;
5. duplicate checkout/webhook/event;
6. out-of-order event;
7. participant timeout rồi trả kết quả muộn;
8. compensation tạm thời thất bại;
9. payment success nhưng inventory confirm chưa xác định;
10. unauthorized user đọc/cancel order người khác.

### Exit criteria

- mọi transition/compensation có audit history và correlation ID;
- restart service giữa Saga không làm mất state;
- không có double charge/double reservation trong retry tests;
- manual runbook xử lý stuck Saga đã được diễn tập.

## Phase 5 — Notification và software hardening (2 tuần)

### Công việc

- notification inbox/retry/DLT và Mailpit/SES adapter;
- OpenTelemetry traces qua HTTP/Kafka;
- resilience timeout/circuit breaker/fault tests — source policy và module fault tests `DONE`; còn runtime dashboard/fault drill trong môi trường release;
- E2E Playwright cho customer/admin critical path;
- performance baseline và indexes từ query plan;
- OWASP-focused tests, dependency/secret/container scan;
- API/event contract freeze v1 và release notes.

### Software release gate

- tất cả automated tests pass;
- backend ≥ 80% line, ≥ 70% branch; critical domain cao hơn theo CI plan;
- 0 blocker/critical issue mới; 0 critical/high-fixable CVE chưa xử lý;
- checkout E2E pass trên clean local environment;
- backup/restore database local đã thử;
- image từng service build non-root và smoke test pass.

Chỉ sau gate này mới bắt đầu phase infrastructure triển khai thật.

## Phase 6 — Container and GitOps packaging (1–2 tuần)

- multi-stage Dockerfiles, health probes, graceful shutdown;
- Helm chart base + environment values;
- config/secrets contract và resource requests/limits;
- tạo GitOps repository, Argo CD project/application design;
- Terraform module cho S3/IAM/DNS nếu dùng AWS.

Exit: render/lint chart pass; manifest security checks pass; image pin bằng SHA/digest.

## Phase 7 — K3s platform foundation (1–2 tuần)

- provision Profile A hoặc B đã chọn bằng IaC/runbook;
- disable Traefik, cài cert-manager và Istio revision;
- namespaces, quotas, Pod Security, default-deny NetworkPolicy;
- persistent storage và backup target;
- cài Argo CD bootstrap, chưa deploy production app ngay.

Exit: cluster recreate được; TLS/mTLS test pass; admin endpoints không public.

## Phase 8 — Jenkins CI và Docker Hub (1–2 tuần)

- Jenkins LTS host riêng + JCasC + ephemeral agents;
- multibranch pipeline, parallel test stages và published reports;
- JaCoCo/Sonar quality gate, SAST/SCA/secret/image scans;
- SBOM, Cosign signing, Docker Hub immutable images;
- PR status checks và protected branch policy.

Exit: một commit lỗi test/coverage/security bị chặn; main build tạo signed image và GitOps dev PR.

## Phase 9 — Argo CD dev + observability (1–2 tuần)

- deploy `eshop-dev`, auto-inject sidecars và STRICT mTLS;
- deploy dependencies/dev data; seed data không chứa PII;
- Prometheus/Grafana/Loki/Tempo/OTel;
- smoke/E2E sau sync, dashboard và alert/runbook links;
- fault drill: kill pod, Kafka unavailable, DB unavailable, projection lag.

Exit: commit → CI → image → GitOps PR → Argo sync → smoke test traceable end-to-end.

## Phase 10 — Production promotion (1–2 tuần)

- tạo `eshop-prod` với credential/data/topic/bucket riêng;
- production Keycloak hostname/TLS/proxy hardening;
- restore rehearsal và migration rollback compatibility;
- promote đúng digest đã chạy dev bằng approved PR;
- canary/rollback exercise, cost alerts và availability checks;
- verify deployment không chứa Axon Server image/endpoint/license; chỉ Catalog/Order có Axon Framework dependency theo ADR-001.

Exit: prod smoke pass; rollback và restore được chứng minh; runbook/on-call contacts hoàn chỉnh.

## Milestone demo đề xuất

| Milestone | Demo có giá trị |
|---|---|
| M1 | Login + admin tạo product + catalog projection xuất hiện |
| M2 | Cart + concurrent stock reservation không oversell |
| M3 | Checkout Saga thành công và compensation khi payment fail |
| M4 | Trace request xuyên service/Kafka và DLT recovery |
| M5 | Jenkins chặn quality gate, ký image, Argo CD deploy dev |
| M6 | Promote cùng digest sang prod và rollback bằng Git revert |

## Các ADR bắt buộc trước khi code liên quan

1. Payment provider sandbox đầu tiên.
2. PostgreSQL/Mongo self-host hay managed cho production demo.
3. K3s Profile A hay B và ngân sách tháng.
4. SOPS hay External Secrets.
5. Event schema JSON Schema hay Avro/Schema Registry.
6. Một Keycloak realm với client tách env hay realm tách env (khuyến nghị tách env).

## Việc không nên làm sớm

- tách thêm shipping/review/promotion/customer service trước khi MVP chạy;
- Kubernetes operator cho mọi database ngay từ ngày đầu;
- event sourcing toàn hệ thống chỉ vì Catalog/Order dùng Axon;
- deploy thẳng từ Jenkins bằng `kubectl`;
- dùng `latest`, wildcard CORS, public S3 bucket hoặc token ở localStorage;
- đặt coverage 100% và viết test vô nghĩa để đạt số;
- gọi namespace `prod` là high availability khi cluster chỉ có một node.
