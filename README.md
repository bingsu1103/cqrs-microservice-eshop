# CQRS Microservice Eshop

Blueprint cho một cửa hàng thiết bị công nghệ (chuột, bàn phím, màn hình, phụ kiện), xây bằng Spring Boot, Next.js, PostgreSQL, MongoDB, Kafka, Keycloak và triển khai GitOps lên K3s.

## Tài liệu thiết kế

1. [Master plan](docs/00-master-plan.md) — phạm vi, nguyên tắc và lộ trình tổng thể.
2. [Software design](docs/01-software-design.md) — nghiệp vụ, service boundary, CQRS, Saga, bảo mật, database và cây thư mục.
3. [Service architecture conventions](docs/04-service-architecture-conventions.md) — template CQRS `command/query`, template MVC và data flow bắt buộc.
4. [Infrastructure design](docs/02-infrastructure-design.md) — K3s, Istio, Jenkins, Argo CD, Docker Hub, S3 và observability.
5. [Delivery backlog](docs/03-delivery-backlog.md) — các phase, đầu ra và tiêu chí hoàn thành.

## Thứ tự thực hiện

Phần mềm được hoàn thiện và kiểm thử bằng môi trường local trước. Chỉ sau khi API contract, luồng đặt hàng và các quality gate ổn định mới triển khai hạ tầng K3s/GitOps. Docker Compose phục vụ development không được xem là phase infrastructure production.
