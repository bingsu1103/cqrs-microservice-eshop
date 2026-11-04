# ADR-001: Dùng Axon Framework 4 embedded, không dùng Axon Server

- Status: **Accepted**
- Date: 2026-11-04
- Owners: project owner

## Context

Các service CQRS cần bám theo convention của project tham chiếu `microservice-hoc`: tách `command` và `query`, dùng `CommandGateway`, `QueryGateway`, Aggregate, command/event handler và projection.

Project cá nhân không mua gói Axon. Axon Framework 4 là mã nguồn mở Apache 2.0 và có thể chạy không cần Axon Server. Vì vậy cần tách rõ hai khái niệm:

1. **Axon Framework** là thư viện nhúng trong từng Spring service để triển khai CQRS/Event Sourcing/Saga;
2. **Axon Server** là hạ tầng riêng để routing và event store, không thuộc baseline này.

## Decision

`catalog-service` và `order-service` dùng Axon Framework 4 embedded nhưng không triển khai Axon Server.

- Tắt Axon Server connector bằng cấu hình và không đưa Axon Server vào Docker Compose/K3s.
- Command/Query Bus chạy trong tiến trình của service; không route command/query xuyên microservice bằng Axon.
- PostgreSQL của từng service chứa Axon JPA event store, token store và Saga store tương ứng.
- Aggregate được phục hồi từ event store; MongoDB chỉ là read model có thể xoá và dựng lại.
- `order-service` dùng Axon Saga cho orchestration, state Saga lưu bằng JPA trong PostgreSQL.
- Kafka truyền integration events giữa bounded contexts.
- Transactional outbox chuyển domain event đã chọn thành integration event; không publish Kafka trực tiếp trong Aggregate.
- Inbox/idempotency bảo đảm at-least-once delivery không tạo side effect lặp.
- Inventory, Cart, Payment và Notification không dùng Axon; các service này theo MVC/service-layer thông thường.

## Order Saga implementation

Axon Saga trong `order-service` chỉ điều phối workflow. Mỗi transition:

1. consume integration event hoặc nhận command;
2. kiểm tra inbox/event ID để chống xử lý lặp;
3. Saga gửi command nội bộ qua Axon hoặc ghi outbox command cho participant bên ngoài;
4. Saga state/token được persistence trong PostgreSQL;
5. outbox relay publish Kafka;
6. participant MVC xử lý idempotently và phát result event về Kafka.

Deadline dùng Axon deadline manager với persistence phù hợp; không giữ transaction mở trong lúc chờ service khác.

## Consequences

### Positive

- giữ đúng convention CQRS/Axon của project tham chiếu;
- không có chi phí Axon Server và không phải vận hành thêm một cluster stateful;
- event store, token và Saga state được backup cùng PostgreSQL;
- Kafka vẫn là ranh giới integration rõ ràng giữa các microservice.

### Trade-offs

- command/query bus chỉ chạy local; không có distributed routing/dashboard của Axon Server;
- phải quản trị bảng event/token/Saga trong PostgreSQL và theo dõi projection lag;
- event sourcing yêu cầu event versioning/upcaster và cấm sửa lịch sử event tùy tiện;
- phải kiểm tra tương thích chính xác giữa Spring Boot và Axon Framework 4 trước khi khóa version.

## Guardrails

- chỉ `catalog-service` và `order-service` được thêm Axon dependency;
- không có Axon Server image, endpoint, access token hoặc license trong source/deployment;
- Aggregate không gọi REST/Kafka và không chứa JPA/Mongo repository;
- event handler/projection phải idempotent; mọi Saga transition có unit/integration test;
- integration event đi qua outbox; không publish Kafka trước khi local transaction commit;
- event class đã persisted chỉ được tiến hóa bằng version/upcaster, không sửa phá vỡ replay.

## References

- [Axoniq licensing](https://docs.axoniq.io/axoniq-platform-reference/licensing/)
- [Axon Framework repository and Apache-2.0 license](https://github.com/AxonIQ/AxonFramework)
- [Axon Framework Spring Boot integration without Axon Server](https://docs.axoniq.io/axon-framework-reference/4.12/spring-boot-integration/)
- [Axon event store infrastructure](https://docs.axoniq.io/axon-framework-reference/4.13/events/infrastructure/)
