# Service implementation order

Trạng thái: `TODO` → `IN PROGRESS` → `DONE`; `REWORK` nghĩa là scaffold đã có nhưng chưa đúng architecture decision mới và chưa được commit.

| Thứ tự | Service/capability | Trạng thái | Exit criteria chính |
|---:|---|---|---|
| 0 | Architecture decisions | IN PROGRESS | ADR-001 dùng Axon Framework 4 embedded, không Axon Server; thống nhất hai service template |
| 1 | Catalog Service — command side | DONE | Product/Brand/Category aggregate; JPA event store; uniqueness reservation; transactional outbox |
| 2 | Catalog Service — query side | DONE | Mongo projections, public/admin query, filter/search/page, shadow rebuild và real-container verification |
| 3 | Identity + Next.js BFF | DONE | Keycloak Authorization Code + PKCE; Redis server-side tokens; secure cookie, CSRF, refresh/logout và fixed-target BFF proxy |
| 4 | API Gateway | DONE | Keycloak JWT + audience/roles, CORS allowlist, Catalog routing, Redis token bucket, request limit và UUID correlation ID |
| 5 | Inventory Service | DONE | PostgreSQL ACID, immutable ledger, idempotent adjust/reserve/release/confirm, Kafka command inbox, batch Saga result events, expiry/outbox và concurrent no-oversell tests |
| 6 | Cart Service | DONE | Redis cart TTL, ownership, checkout revalidation |
| 7 | Order Service | IN PROGRESS | CQRS core, event/Saga store, Mongo projection/rebuild, Kafka outbox/inbox, Inventory/Payment participant contract, persistent timeout/manual recovery đã có; còn full Kafka E2E |
| 8 | Payment Service | IN PROGRESS | Braintree Sandbox Hosted Fields/sale/refund/reconciliation là demo mặc định; VNPay adapter cũ được giữ; còn credential-local E2E và VND merchant account |
| 9 | Notification Service | IN PROGRESS | PostgreSQL inbox, Order enriched outbox, Kafka consumer, versioned email templates, SMTP Mailpit adapter và exponential retry/DLT đã có; còn real E2E/failure drill |
| 10 | Cross-service hardening | TODO | contracts, E2E, tracing, failure drills, release gate |

Service CQRS đi theo vertical slice: command/controller → command → aggregate → event → projection → query → tests. Service thường đi theo controller → service → domain → repository → tests. Không tạo skeleton rỗng cho tất cả services cùng lúc.
