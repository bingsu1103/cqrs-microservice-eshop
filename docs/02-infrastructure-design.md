# Infrastructure design plan

## 1. Mục tiêu và nguyên tắc

- ưu tiên self-host cho thành phần học tập và workload không tạo lock-in;
- AWS chỉ dùng nơi managed service tạo giá trị rõ: S3, DNS/certificate tùy chọn, email tùy chọn;
- `dev` và `prod` tách namespace, credential, database và Kafka topic; không chỉ tách bằng profile;
- Git là desired state, Argo CD là deploy actor duy nhất;
- Jenkins build/test/push/update image tag, không `kubectl apply` application;
- production nhỏ vẫn cần backup, rollback và resource limits, nhưng không tự nhận là HA nếu chỉ có một máy/node.
- Axon Framework chạy embedded trong Catalog/Order; không triển khai Axon Server ở local, CI hay K3s.

## 2. Kiến trúc đề xuất

```mermaid
flowchart TB
    DEV[Developer] -->|git push / PR| SRC[Application Git repository]
    SRC --> J[Jenkins Controller]
    J --> AG[Ephemeral Jenkins Agent]
    AG -->|test, scan, build| DH[(Docker Hub)]
    AG -->|PR/update image digest| GITOPS[GitOps repository]

    subgraph K3S[K3s cluster]
      ARGO[Argo CD]
      ISTIOD[Istiod]
      ING[Istio Ingress Gateway]
      OBS[Prometheus + Grafana + Loki + Tempo]

      subgraph DEVNS[namespace: eshop-dev]
        DAPP[App pods + Envoy sidecars]
        DDATA[Dev stateful dependencies]
      end
      subgraph PRODNS[namespace: eshop-prod]
        PAPP[App pods + Envoy sidecars]
      end
      subgraph DATANS[namespace: data-platform]
        KAFKA[Kafka]
      end
    end

    GITOPS -->|watch/reconcile| ARGO
    ARGO --> DEVNS
    ARGO --> PRODNS
    DH --> DAPP
    DH --> PAPP
    USER[Internet] -->|HTTPS| ING
    ING --> DAPP
    ING --> PAPP
    PAPP --> PG[(PostgreSQL)]
    PAPP --> MONGO[(MongoDB)]
    PAPP --> REDIS[(Redis)]
    PAPP --> S3[(AWS S3)]
    OBS --> PAPP
    OBS --> DAPP
```

## 3. Topology K3s thực tế

### Profile A — portfolio tiết kiệm, khuyến nghị ban đầu

- 1 K3s server node: tối thiểu 4 vCPU/16 GB RAM; 8 vCPU/24–32 GB thoải mái hơn với Istio + observability + data stack.
- Jenkins controller chạy trên VM/máy riêng; build agent có thể là Docker agent trên cùng host Jenkins.
- PostgreSQL/Mongo/Redis có thể self-host ngoài K3s bằng Docker/VM ở giai đoạn học; backup sang object storage.
- Kafka dùng KRaft single broker ở dev; production demo vẫn chỉ là single point of failure và phải ghi rõ.
- Replica application: dev 1, prod 2 cho stateless service nếu tài nguyên cho phép.

Profile này rẻ nhưng **không HA**. Namespace dev/prod là isolation logic, không chống node failure.

### Profile B — gần production hơn

- 3 K3s server nodes, mỗi node 4 vCPU/8–16 GB, odd quorum với embedded etcd;
- 2–3 worker nodes tùy tải; anti-affinity/topology spread cho replicas;
- external load balancer hoặc cloud LB; persistent volume có replication (Longhorn) nhưng vẫn cần off-cluster backup;
- data services chạy managed hoặc trên cụm/database nodes riêng;
- Jenkins vẫn ngoài application cluster để CI không tranh tài nguyên và còn phục hồi được cluster.

Với project cá nhân, bắt đầu Profile A và chỉ nâng Profile B sau khi có nhu cầu demo failure/HA. Không chạy 3 EC2 chỉ để gọi là production nếu chi phí không phù hợp.

## 4. Phân bổ self-host và cloud

| Thành phần | Ưu tiên | Phương án | Ghi chú |
|---|---|---|---|
| K3s | Self-host/VPS/EC2 | 1 node trước, 3 nodes khi học HA | Tắt bundled Traefik để tránh chồng ingress với Istio |
| Jenkins | Self-host VM riêng | controller + ephemeral agents | Backup `JENKINS_HOME`, hạn chế plugin |
| Argo CD | Self-host trong K3s | Helm chart pinned version | Không public admin UI trực tiếp |
| Istio | Self-host | `istiod` + ingress gateway, sidecar mode | Pin supported release tương thích K3s/Kubernetes |
| PostgreSQL | Self-host ban đầu | CloudNativePG hoặc VM/Postgres | RDS đáng cân nhắc khi ưu tiên vận hành hơn chi phí |
| MongoDB | Self-host dev | Mongo Community + backup | Atlas free tier có thể dùng dev nếu còn phù hợp |
| Redis | Self-host | standalone dev; persistence theo nhu cầu | Cart mất cache phải có behavior rõ |
| Kafka | Self-host | Strimzi KRaft | Tốn RAM; tránh đặt trên micro instance |
| Axon Server | Không triển khai | Axon Framework 4 embedded + PostgreSQL JPA event store | Không cần license/gói Axon Server |
| Object storage | AWS S3 | private bucket + presigned URL | MinIO cho local/dev offline |
| Email | SES hoặc provider free | qua notification adapter | SES có sandbox/verification constraints |
| Registry | Docker Hub | private/public repository | CI login bằng access token, không password |
| DNS/TLS | Cloudflare + cert-manager/Let’s Encrypt hoặc Route 53 | DNS-01 ưu tiên | Không commit private key |
| Metrics/dashboard | Prometheus + Grafana | kube-prometheus-stack | retention theo disk budget |
| Logs/traces | Loki + Tempo + OTel Collector | self-host | sampling để kiểm soát storage |

AWS Free Tier hiện phụ thuộc ngày tạo account và credit plan, vì vậy không thiết kế ngân sách dựa trên giả định “EC2/S3 miễn phí vĩnh viễn”. Bật AWS Budgets/cost alerts ngay ngày đầu, dùng lifecycle policy cho S3 và không đặt database quan trọng trên instance có thể bị đóng khi free plan hết hạn.

## 5. Namespace và tenancy

```text
argocd                 Argo CD controllers
istio-system           istiod, gateways
observability          Prometheus, Grafana, Loki, Tempo, OTel Collector
data-platform          Kafka và shared data tooling
eshop-dev              dev workloads + dev-only dependencies nếu cần
eshop-prod             prod workloads
cert-manager           certificate controllers
external-secrets       secret synchronization nếu dùng
```

Dev/prod bắt buộc có:

- service account riêng;
- Postgres database/user, Mongo database/user, Redis prefix/instance riêng;
- Kafka topic prefix hoặc topic set riêng và consumer group riêng;
- S3 bucket hoặc prefix + IAM policy riêng; ưu tiên bucket riêng cho prod;
- Keycloak realm/client riêng hoặc tối thiểu client/redirect URI/secret riêng;
- NetworkPolicy và ResourceQuota riêng;
- encryption key/secret riêng; không copy production data sang dev.

PostgreSQL của Catalog/Order phải backup cả Axon event store, token store và Saga store. Không được xem MongoDB projection là nguồn backup; projection phải có runbook rebuild từ event store.

## 6. Istio sidecar mesh

### Cài đặt

- tắt Traefik khi tạo K3s (`--disable traefik`) vì Istio ingress gateway đảm nhiệm ingress;
- cài Istio bằng Helm qua Argo CD, pin minor/patch version đang được support và tương thích Kubernetes version của K3s;
- label `eshop-dev` và `eshop-prod` bằng revision label để auto-inject sidecar;
- verify mọi application pod có container `istio-proxy`; các job migration cần quyết định inject hoặc disable rõ ràng;
- dùng revision-based upgrade: install control plane revision mới → canary namespace/workload → migrate → remove revision cũ.

### Security policy

- `PeerAuthentication` mesh/namespace: `STRICT` mTLS;
- `AuthorizationPolicy`: default deny, allow theo service account và port/path cần thiết;
- JWT end-user do Spring Security verify; Istio không thay application authorization;
- outbound access dùng `ServiceEntry`/egress policy cho S3, payment và email endpoints;
- ingress chỉ expose storefront/gateway và Keycloak protocol endpoint cần thiết; không expose Postgres, Kafka, metrics hay Keycloak management port.

### Traffic management

- readiness/startup probe đúng trước khi thêm retry;
- timeout rõ cho mọi route; retry chỉ GET/idempotent request và lỗi transient;
- outlier detection/circuit breaking hợp lý;
- canary deployment dev trước; production dùng weighted route 90/10 khi service quan trọng và có metrics rollback.

Sidecar tiêu tốn CPU/RAM theo mỗi pod. Đặt requests ban đầu dựa trên đo thực tế, không copy một giá trị lớn cho mọi service.

## 7. CI với Jenkins

### Kiến trúc Jenkins

- controller riêng, không chạy build trực tiếp trên controller;
- ephemeral Docker/Kubernetes agents với image toolchain đã pin;
- Configuration as Code (JCasC), plugin list có version, credentials từ secret store;
- multibranch pipeline; Jenkinsfile trong application repo;
- webhook từ Git provider, không polling liên tục;
- cache Maven/npm tách khỏi workspace, kiểm soát poisoning và không cache secret.

### Pipeline pull request

```mermaid
flowchart LR
    A[Checkout] --> B[Lint + compile]
    B --> C[Unit tests]
    C --> D[Integration + contract tests]
    D --> E[Coverage gate]
    E --> F[SAST + dependency + secret scan]
    F --> G[Build images]
    G --> H[Container scan + SBOM]
    H --> I[Ephemeral smoke test]
    I --> J[PR quality status]
```

Không push release image hoặc deploy production từ untrusted PR.

### Pipeline main/release

1. Lặp lại test/gate trên clean checkout.
2. Build image multi-stage, non-root, read-only compatible.
3. Tag immutable: `service:<git-sha>`; semver tag chỉ là alias.
4. Scan image; ký bằng Cosign; xuất SBOM CycloneDX/SPDX.
5. Push Docker Hub.
6. Mở PR vào GitOps repo cập nhật **digest** cho dev.
7. Argo CD sync dev; chạy smoke/E2E.
8. Promotion production bằng PR riêng + approval; cùng image digest đã test, không rebuild.

### Quality gates đề xuất

| Gate | Ngưỡng ban đầu | Quy tắc |
|---|---:|---|
| Unit + integration tests | 100% pass | Không flaky retry để che lỗi |
| JaCoCo line coverage | ≥ 80% tổng module backend | Chặn pipeline |
| JaCoCo branch coverage | ≥ 70% tổng module backend | Chặn pipeline |
| New/changed code coverage | ≥ 85% | Sonar quality gate |
| Critical domain packages | ≥ 90% line, ≥ 80% branch | Order/Payment/Inventory |
| Frontend statements/lines | ≥ 80% | Vitest/Jest |
| Frontend branches | ≥ 70% | Vitest/Jest |
| Sonar blocker/critical issue | 0 new | Chặn pipeline |
| Dependency/container CVE | 0 critical; 0 high có fix | Waiver phải có expiry/owner |
| Secret scan | 0 verified secret | Chặn ngay |
| Contract compatibility | 100% pass | Chặn breaking event/API |

Coverage là guardrail, không phải mục tiêu duy nhất. Generated code, DTO thuần và migration được exclude có lý do; không exclude domain để làm đẹp số.

## 8. CD với Argo CD và GitOps

### Tách repository

- `eshop-app`: source code, Dockerfile, Jenkinsfile, base Helm chart;
- `eshop-gitops`: desired state, environment values và platform applications.

Nếu muốn bắt đầu một repo, vẫn giữ directory boundary; tách GitOps repo trước khi production để application CI không tự sửa quyền/platform source.

```text
eshop-gitops/
├── bootstrap/
│   ├── root-app.yaml
│   └── projects/
├── platform/
│   ├── istio/
│   ├── cert-manager/
│   ├── observability/
│   └── data-platform/
├── apps/
│   ├── base/
│   │   ├── catalog-service/
│   │   └── ...
│   └── environments/
│       ├── dev/
│       └── prod/
└── clusters/
    └── personal-k3s/
```

### Argo CD policy

- app-of-apps/ApplicationSet cho platform và applications;
- dev: auto-sync + prune + self-heal;
- prod: auto-sync có thể bật sau khi ổn định; promotion vẫn cần PR approval, sync window và health check;
- `PruneLast`, PDB và ordered rollout cho workload stateful;
- migration là PreSync/Sync hook idempotent; backup trước destructive migration;
- Argo CD Project giới hạn destination namespace/repository/kind;
- không cho Jenkins admin token Argo CD/Kubernetes.

### Rollback

- application rollback bằng revert GitOps commit về image digest trước;
- database migration tuân expand–migrate–contract để app version trước còn chạy được;
- rollback tự động/canary dựa trên error rate, latency và business metric, không chỉ pod health.

## 9. Docker Hub strategy

- repository theo service: `dockerhub-user/eshop-catalog`, ...;
- immutable SHA tag + digest; cấm dùng `latest` ở manifests;
- Docker Hub token riêng cho Jenkins với quyền push tối thiểu;
- cluster dùng read-only pull token trong imagePullSecret, rotate định kỳ;
- theo dõi pull-rate limit; tránh rollout đồng loạt không cần thiết;
- image base pin digest, chạy user non-root, drop capabilities, read-only root filesystem khi có thể.

## 10. Storage, backup và disaster recovery

### S3

- bucket private, Block Public Access, versioning và server-side encryption;
- presigned PUT/GET TTL ngắn; validate object metadata sau upload;
- lifecycle chuyển/xóa object cũ; CORS bucket chỉ allow storefront origin/method cần thiết;
- IAM role/user chỉ được truy cập prefix/bucket đúng environment.

### Database và platform

- PostgreSQL: daily full/base backup + WAL/PITR nếu production quan trọng; restore drill hàng quý/tháng trong portfolio;
- Mongo: scheduled dump/snapshot + oplog strategy nếu replica set;
- Kafka: không xem retention là backup của database; event quan trọng có source/outbox và retention đủ replay;
- Jenkins: backup JCasC, job config cần thiết và credential reference; không backup secret plaintext vào Git;
- Argo CD: desired state đã ở Git; backup external secrets/key material và cluster bootstrap instructions;
- Longhorn/local-path PV không thay offsite backup.

Đặt RPO/RTO ban đầu: dev best effort; prod demo RPO 24h/RTO 4h, sau đó cải thiện dựa trên restore drill.

## 11. Monitoring, logging và alerting

### Signals

- metrics: RED (rate/errors/duration) cho API, USE cho node/container, JVM/GC, DB pool, Kafka lag, Saga duration/failure;
- traces: W3C trace context qua HTTP và Kafka headers; sampling 100% lỗi, tỷ lệ thấp cho success;
- logs: JSON với timestamp, service, env, traceId, correlationId, orderId đã kiểm soát; không log token/PII;
- business metrics: checkout started/confirmed/cancelled, payment success rate, stock reservation failures.

### Alert tối thiểu

- service error rate/latency vượt SLO;
- pod crash loop hoặc unavailable replicas;
- Kafka consumer lag/DLT tăng;
- Saga stuck quá deadline;
- PostgreSQL disk/connection saturation và backup failure;
- certificate/secret/license sắp hết hạn;
- Argo CD OutOfSync/Degraded kéo dài;
- AWS budget/cost anomaly.

Grafana dashboard chia theo environment và service. Alert phải có runbook link; dev alert không được đánh thức như prod.

## 12. Security hardening cluster

- K3s version được pin và nâng cấp theo maintenance window;
- RBAC least privilege, service account token auto-mount tắt nếu không cần;
- Pod Security Admission `restricted` cho app namespaces với exception có tài liệu;
- NetworkPolicy default deny ingress/egress, allow DNS/mesh/control/data endpoints cần thiết;
- SOPS + age cho GitOps secrets hoặc External Secrets với cloud secret store; sealed data không đồng nghĩa secret không cần rotate;
- Trivy/Grype scan, Cosign signature verification bằng admission policy khi phase ổn định;
- cert-manager tự động TLS, HSTS ở ingress;
- Keycloak production hostname cố định, proxy headers bị overwrite, management port không public;
- admin surfaces (Jenkins, Argo CD, Grafana, Keycloak admin) qua VPN/Tailscale/allowlist + MFA;
- audit Kubernetes/API và dependency upgrade bot.

## 13. Capacity và resource budget ban đầu

Đây chỉ là request khởi điểm, phải điều chỉnh bằng metrics:

| Workload | CPU request | Memory request | Replicas dev/prod |
|---|---:|---:|---:|
| Spring service | 100–250m | 256–512Mi | 1 / 2 |
| Next.js | 100m | 256Mi | 1 / 2 |
| Envoy sidecar | 50–100m | 64–128Mi | mỗi pod |
| Istiod | 250m | 512Mi | 1 / 1–2 theo profile |
| Prometheus | 300m | 1–2Gi | 1 |
| Kafka single dev | 500m | 1–2Gi | 1 |

Java container dùng percentage-based heap và memory limit; đặt startup probe để JVM không bị kill trong warm-up. Stateful services cần sizing/benchmark riêng, không áp bảng này máy móc.

## 14. Quyết định cloud/cost trước khi provision

Trước khi tạo tài nguyên:

1. kiểm tra ngày tạo AWS account và loại Free Tier/credit hiện tại;
2. lập monthly budget + email alert ở các mốc nhỏ;
3. chọn region gần user nhưng cân nhắc giá/data transfer;
4. dùng Terraform cho S3/IAM/DNS và state backend an toàn;
5. ghi rõ destroy/backup plan; không để tài nguyên test chạy quên;
6. không đặt `prod` quan trọng vào free plan có thể bị đóng khi hết hạn.

## 15. Nguồn phiên bản cần kiểm tra lúc triển khai

Không hardcode version từ bản plan này. Khi bắt đầu Infra phase, chọn một compatibility matrix đã kiểm thử và pin chính xác:

- K3s/Kubernetes version;
- Istio supported release và Kubernetes support window;
- Argo CD, cert-manager, Strimzi, Prometheus stack chart versions;
- Keycloak, PostgreSQL, MongoDB, Redis và Kafka versions;
- Jenkins LTS, plugin lock list và agent toolchains.

Official references dùng khi chốt ADR:

- [Istio supported releases](https://istio.io/latest/docs/releases/supported-releases/)
- [Istio sidecar injection](https://istio.io/latest/docs/setup/additional-setup/sidecar-injection/)
- [Keycloak reverse proxy](https://www.keycloak.org/server/reverseproxy)
- [Keycloak hostname configuration](https://www.keycloak.org/server/hostname)
- [AWS Free Tier FAQ](https://aws.amazon.com/free/free-tier-faqs/)
