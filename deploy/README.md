# CI/CD e-shop trên AWS

Terraform và Ansible được cấu hình để triển khai 9 ứng dụng trong [danh mục dịch vụ](services.json). Terraform tạo 1 K3s server `t3.small` và 9 worker `t3.micro`, mỗi worker chạy một replica của ứng dụng tương ứng. Eureka phục vụ discovery trong cluster. Route 53 trỏ domain storefront về Elastic IP của server. Traefik cấp HTTPS qua Let's Encrypt và chỉ công khai storefront.

Workflow `.github/workflows/ci-cd.yml` hiện được giữ ở local. Các bước GitHub Actions bên dưới áp dụng khi workflow được đưa lên GitHub.

## Hạ tầng có sẵn trước khi chạy workflow

- Terraform ở [deploy/terraform](terraform/) dùng [tham số mẫu](terraform/terraform.tfvars.example). Provision hạ tầng bằng quy trình Terraform riêng. Workflow tìm EC2 đang chạy qua tag `EshopCluster`, `EshopRole`, `EshopService`, rồi truy cập qua AWS Systems Manager với GitHub OIDC. Nếu tài khoản đã có GitHub OIDC provider, điền `github_oidc_provider_arn`.
- Cần public hosted zone Route 53 đã được uỷ quyền DNS, hostname chưa bị dùng cho workload khác, và đường vào TCP 80/443 để Let's Encrypt xác thực. Worker có public IPv4 cho outbound tới AWS SSM, S3 và registry. Security group worker chỉ nhận lưu lượng K3s từ các node cùng cluster.
- PostgreSQL, MongoDB, Redis, Kafka, Keycloak, SMTP và bucket ảnh là các dịch vụ ngoài cluster. Chuẩn bị database và user cho từng ứng dụng, broker và quyền truy cập topic, realm/client, và bucket ảnh. Node phải phân giải DNS và truy cập được các endpoint này. Dùng `existing_public_subnet_id` nếu đang có public subnet cùng VPC với backend riêng. Dùng output `nodes_security_group_id` để giới hạn inbound tại các backend AWS.
- Keycloak cần issuer HTTPS, audience `api-gateway`, client confidential `storefront-bff`, và các role theo [realm hiện có](../apps/storefront-web/keycloak/eshop-dev-realm.json). Đăng ký redirect URI `https://<domain>/api/auth/callback` và post-logout redirect `https://<domain>/`. Dùng tài khoản và credential riêng cho môi trường này.
- Bucket ảnh cần cho phép trình duyệt từ origin storefront upload theo presigned URL, bao gồm CORS cho `PUT`. Để bật thanh toán sandbox Braintree, cung cấp `BRAINTREE_MERCHANT_ID`, `BRAINTREE_PUBLIC_KEY`, `BRAINTREE_PRIVATE_KEY` và `BRAINTREE_MERCHANT_ACCOUNT_ID` cho `payment-service`. Nếu dùng VNPay, đăng ký đường dẫn IPN `/api/bff/api/v1/payments/vnpay/ipn` trên domain storefront và cung cấp cấu hình sandbox của VNPay.

## Cấu hình GitHub Actions

Tạo environment `production` và giới hạn deployment branch ở `master`. Đặt các giá trị sau trong GitHub.

| Phạm vi | Loại | Tên |
|---|---|---|
| Repository | Variables | `SONAR_HOST_URL`, `SONAR_BACKEND_PROJECT_KEY`, `SONAR_STOREFRONT_PROJECT_KEY`, `DOCKERHUB_NAMESPACE` |
| Repository | Secrets | `SONAR_TOKEN`, `DOCKERHUB_USERNAME`, `DOCKERHUB_TOKEN` |
| Environment `production` | Variables | `AWS_REGION`, `AWS_DEPLOY_ROLE_ARN`, `ESHOP_CLUSTER_NAME`, `ACME_EMAIL` |
| Environment `production` | Secrets | `DOCKERHUB_PULL_USERNAME`, `DOCKERHUB_PULL_TOKEN`, `ESHOP_RUNTIME_JSON` |

- Tạo hai project SonarQube với main branch `master`, cấp quyền phân tích cả hai project cho `SONAR_TOKEN` và bảo đảm GitHub-hosted runner truy cập được SonarQube. Java dùng JaCoCo, storefront dùng LCOV. PR chạy Gitleaks và bộ kiểm tra ứng dụng. Push hoặc chạy thủ công trên `master` cần qua cả hai Quality Gate trước khi phát hành.
- Tạo các repository Docker Hub dạng `eshop-<tên-ứng-dụng>` trong `DOCKERHUB_NAMESPACE`. CI dùng token có quyền push, còn CD dùng credential chỉ có quyền pull.
- Điền `AWS_DEPLOY_ROLE_ARN` từ output `github_deploy_role_arn`. `AWS_REGION` và `ESHOP_CLUSTER_NAME` khớp với tham số Terraform.
- Dùng [mẫu runtime](runtime.example.json) để tạo secret `ESHOP_RUNTIME_JSON`. Mọi giá trị môi trường phải là chuỗi. Nếu broker dùng SASL, thêm các biến `SPRING_KAFKA_*` tương ứng vào từng ứng dụng dùng Kafka. Nếu dùng Redis Cluster, dùng endpoint/cấu hình phù hợp và DB 0. Mẫu dùng riêng các logical database cho Redis standalone. Thêm token hoặc mật khẩu thật trong GitHub Environment Secrets.

## Phát hành và khôi phục

```text
Test + Gitleaks + SonarQube Quality Gate
    -> Docker Hub với tag Git SHA
    -> Artifact chứa digest của từng image
    -> Ansible qua AWS SSM
    -> K3s Deployment + Service + HTTPS Ingress
    -> Smoke test homepage và Storefront BFF -> Gateway -> Catalog
```

Khi workflow đã có trên GitHub, push lên `master` tự kích hoạt CI/CD. Chạy thủ công từ tab Actions khi cần phát hành lại commit hiện tại. CD chạy nối tiếp và kiểm tra commit còn đứng đầu `master` trước khi deploy. Ansible khởi tạo hoặc cập nhật K3s, cấu hình `imagePullSecret` và áp dụng image theo digest. Kubernetes containerd thực hiện pull trên worker được gán.

Lần phát hành được đánh dấu thành công sau khi đủ 9 rollout và cả hai HTTP smoke test trả về 200 trên HTTPS. Nếu rollout hoặc smoke test thất bại sau khi đã có bản tốt, Ansible áp dụng lại manifest bản tốt cùng cấu hình runtime tương ứng. Lần đầu thất bại sẽ giữ workload để chẩn đoán. Khôi phục manifest không đảo ngược migration database hay thay đổi hạ tầng. Giữ các digest của bản đang hoạt động trên Docker Hub để có thể khôi phục. Mỗi service chạy một replica với chiến lược `Recreate`, nên có thể gián đoạn ngắn khi thay Pod. K3s server đơn và một subnet phù hợp cho môi trường nhỏ, với ngân sách RAM cần được kiểm chứng trên tải thật.
