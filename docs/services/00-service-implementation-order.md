# Service implementation order

Trạng thái: `TODO` → `IN PROGRESS` → `DONE`; `REWORK` nghĩa là scaffold đã có nhưng chưa đúng architecture decision mới và chưa được commit.

| Thứ tự | Service/capability | Trạng thái | Exit criteria chính |
|---:|---|---|---|
| 0 | Architecture decisions | IN PROGRESS | ADR-001 dùng Axon Framework 4 embedded, không Axon Server; thống nhất hai service template |
| 1 | Catalog Service — command side | REWORK | Refactor scaffold hiện tại sang `command/aggregate`, `command/command`, `command/controller`, `command/event`; JPA event store PostgreSQL |
| 2 | Catalog Service — query side | TODO | `query/controller`, `query/queries`, `query/projection`, MongoDB read model và rebuild projection |
| 3 | Identity + Next.js BFF | TODO | Keycloak login/logout, server-side tokens, secure session/CSRF |
| 4 | API Gateway | TODO | JWT, CORS allowlist, routing, rate limit, correlation ID |
| 5 | Inventory Service | TODO | adjustment ledger, reserve/release/confirm idempotent, concurrency tests |
| 6 | Cart Service | TODO | Redis cart TTL, ownership, checkout revalidation |
| 7 | Order Service | TODO | CQRS/Event Sourcing theo cùng convention; Axon Saga persistence trên PostgreSQL |
| 8 | Payment Service | TODO | provider adapter, signed/idempotent webhook, refund |
| 9 | Notification Service | TODO | Kafka inbox, retry/DLT, email templates |
| 10 | Cross-service hardening | TODO | contracts, E2E, tracing, failure drills, release gate |

Service CQRS đi theo vertical slice: command/controller → command → aggregate → event → projection → query → tests. Service thường đi theo controller → service → domain → repository → tests. Không tạo skeleton rỗng cho tất cả services cùng lúc.
