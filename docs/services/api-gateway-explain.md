# Giải thích API Gateway

## 1. Vai trò trong hệ thống

`api-gateway` là lớp edge nội bộ nằm giữa Next.js BFF và các backend service.
Gateway không chứa nghiệp vụ bán hàng và không sở hữu database nghiệp vụ.

```mermaid
flowchart LR
    Browser --> BFF[Next.js BFF]
    BFF -->|Bearer access token| GW[API Gateway]
    GW --> CAT[Catalog Service]
    GW --> INV[Inventory Service]
    GW --> CART[Cart Service]
    GW --> ORD[Order Service]
    GW --> PAY[Payment Service]
    GW --> REDIS[(Redis rate-limit buckets)]
    GW -->|JWKS| KC[Keycloak]
```

Gateway có năm trách nhiệm chính:

1. xác minh JWT do Keycloak phát hành;
2. authorization coarse-grained theo route và role;
3. route request tới đúng service;
4. áp dụng CORS, request-size và distributed rate limit;
5. tạo và truyền `X-Correlation-ID` xuyên request.

Authorization nghiệp vụ chi tiết vẫn được kiểm tra lại trong downstream service.
Ví dụ Gateway có thể yêu cầu role `inventory-manager`, nhưng Inventory Service vẫn
phải tự kiểm tra role và invariant tồn kho. Đây là defense in depth.

## 2. Cây thư mục

```text
api-gateway/
├── pom.xml
├── README.md
└── src/
    ├── main/
    │   ├── java/com/ngogia/eshop/gateway/
    │   │   ├── ApiGatewayApplication.java
    │   │   ├── config/
    │   │   │   ├── GatewaySecurityConfiguration.java
    │   │   │   └── GatewayRateLimitConfiguration.java
    │   │   ├── filter/
    │   │   │   └── CorrelationIdWebFilter.java
    │   │   ├── ratelimit/
    │   │   │   └── PrincipalOrIpKeyResolver.java
    │   │   └── security/
    │   │       ├── GatewayAudienceValidator.java
    │   │       ├── KeycloakRoleConverter.java
    │   │       └── SecurityProblemWriter.java
    │   └── resources/application.yml
    └── test/java/com/ngogia/eshop/gateway/
        ├── filter/
        ├── ratelimit/
        └── security/
```

Đây là edge-service nên không có `controller/service/domain/repository`. Gateway
dùng filter chain và route definition, không phải một business service MVC.

## 3. Dependency và runtime

- Spring Boot 4.1.2;
- Spring Cloud Gateway WebFlux 5.0.4 qua BOM 2025.1.4;
- Spring Security OAuth2 Resource Server;
- Reactive Redis/Lettuce;
- Micrometer Prometheus;
- Reactor Netty.

Gateway dùng WebFlux vì request được xử lý non-blocking. Không thêm
`spring-boot-starter-web` hoặc servlet controller vào module này.

## 4. Luồng một request public

Ví dụ `GET /api/v1/catalog/products`:

```mermaid
sequenceDiagram
    participant B as Next.js BFF
    participant C as CorrelationIdWebFilter
    participant S as Spring Security
    participant R as Redis RateLimiter
    participant G as Gateway Router
    participant K as Catalog Service

    B->>C: GET + X-Correlation-ID
    C->>C: validate UUID or generate UUID
    C->>S: mutated request
    S->>S: public GET is permitted
    S->>R: resolve anonymous IP key
    R-->>S: allowed + remaining tokens
    S->>G: matched catalog-service route
    G->>K: forward same path and correlation ID
    K-->>G: catalog response
    G-->>B: response + correlation/rate headers
```

Public nghĩa là không bắt buộc access token. Nếu client chủ động gửi Bearer token
không hợp lệ thì Resource Server vẫn từ chối thay vì bỏ qua token hỏng.

## 5. Luồng một request admin

Ví dụ `POST /api/v1/admin/products`:

1. BFF đọc opaque session cookie.
2. BFF lấy access token thật từ Redis server-side session.
3. BFF gửi request đến Gateway cùng `Authorization: Bearer ...`.
4. Gateway tải/cache public key từ Keycloak JWKS.
5. JWT decoder xác minh chữ ký, thời gian, issuer và audience.
6. `KeycloakRoleConverter` chuyển realm role sang Spring authority.
7. Security chain yêu cầu `ROLE_CATALOG_MANAGER` hoặc `ROLE_ESHOP_ADMIN`.
8. Redis rate limiter dùng immutable JWT subject làm bucket key.
9. Gateway route request đến Catalog Service.
10. Catalog Service xác minh JWT/role lại trước khi chạy command.

Không có session HTTP trong Gateway. Mỗi request được xác thực độc lập.

## 6. JWT validation

`GatewaySecurityConfiguration.gatewayJwtDecoder()` tạo
`NimbusReactiveJwtDecoder` bằng `jwk-set-uri`.

Hai validator được ghép bằng `DelegatingOAuth2TokenValidator`:

- `JwtValidators.createDefaultWithIssuer(issuer)` kiểm tra issuer và các claim
  chuẩn như thời hạn;
- `GatewayAudienceValidator` yêu cầu `aud` chứa `api-gateway`.

Audience check ngăn token dành cho client/resource khác bị dùng nhầm tại Gateway.
Keycloak realm cấu hình protocol mapper để thêm audience này vào access token.

### `GatewayAudienceValidator`

Class triển khai `OAuth2TokenValidator<Jwt>`:

- constructor từ chối audience rỗng để lỗi configuration xuất hiện sớm;
- `validate()` trả success nếu collection `aud` chứa audience bắt buộc;
- nếu thiếu, trả OAuth2 error `invalid_token`.

Không tự decode chuỗi JWT bằng code thủ công. Chữ ký và thuật toán được thư viện
security xử lý.

## 7. Chuyển Keycloak role

Keycloak đặt realm role trong claim:

```json
{
  "sub": "user-id",
  "realm_access": {
    "roles": ["catalog-manager", "eshop-admin"]
  }
}
```

`KeycloakRoleConverter` chuyển thành:

```text
catalog-manager -> ROLE_CATALOG_MANAGER
eshop-admin      -> ROLE_ESHOP_ADMIN
```

Dấu `-` được đổi thành `_`, sau đó role được uppercase. Scope tiêu chuẩn cũng
được giữ dưới dạng `SCOPE_<scope>`.

Principal name phục vụ hiển thị có thể dùng `preferred_username`, nhưng rate-limit
key dùng `sub` vì username có thể thay đổi.

## 8. Security route policy

| Path | Policy |
|---|---|
| `/actuator/health/**` | public cho Kubernetes probes |
| `/actuator/info` | public |
| `/actuator/prometheus` | public trong network nội bộ, hạ tầng sẽ giới hạn ingress |
| `OPTIONS /**` | permit để CORS preflight hoạt động |
| `GET/HEAD /api/v1/catalog/**` | public catalog read |
| `GET /api/v1/inventory/skus/*/availability` | public availability read |
| `/api/v1/inventory/reservations/**` | `ORDER_MANAGER` hoặc `ESHOP_ADMIN` |
| `/api/v1/admin/inventory/**` | `INVENTORY_MANAGER` hoặc `ESHOP_ADMIN` |
| `/api/v1/admin/payments/**` | `ORDER_MANAGER` hoặc `ESHOP_ADMIN` |
| Catalog admin paths | `CATALOG_MANAGER` hoặc `ESHOP_ADMIN` |
| Admin path khác | chỉ `ESHOP_ADMIN` |
| route khác | authenticated |

Các admin path chưa được khai báo cụ thể chỉ cho `ESHOP_ADMIN`, tránh việc một
route admin mới vô tình chỉ yêu cầu user đã đăng nhập.

CSRF bị disable tại Gateway vì Gateway là stateless Resource Server nhận Bearer
token, không xác thực bằng browser cookie. CSRF đã được xử lý tại BFF trước khi
mutation được gửi tới Gateway.

`GET /api/v1/admin/operations/overview` là aggregate nội bộ của Gateway cho
`ESHOP_ADMIN`. Gateway gọi readiness probe của sáu business service với timeout
2 giây và chỉ trả `UP/DOWN` cùng latency; raw Actuator payload không được chuyển
tiếp ra browser.

## 9. CORS

`CorsConfigurationSource` dùng exact-origin allowlist, mặc định:

```text
http://localhost:3000
```

Không dùng wildcard `*`. Các method cho phép gồm `GET`, `HEAD`, `POST`, `PUT`,
`PATCH`, `DELETE`, `OPTIONS`.

Gateway chỉ nhận các request header cần thiết như Authorization, Content-Type,
Idempotency-Key, ETag condition và correlation ID. `allowCredentials=false` vì
browser cookie thuộc BFF và không cần được gửi tới Gateway.

Origin không nằm trong allowlist nhận `403` ở preflight.

## 10. Correlation ID

`CorrelationIdWebFilter` là `WebFilter` với thứ tự cao nhất. Dùng WebFilter thay
vì chỉ dùng Gateway GlobalFilter giúp cả lỗi `401/403` của Spring Security cũng
có correlation ID.

Quy tắc:

- chấp nhận duy nhất canonical UUID dài 36 ký tự;
- normalize UUID về lowercase;
- giá trị sai, chứa dữ liệu lạ hoặc bị thiếu sẽ bị thay bằng UUID mới;
- ghi giá trị vào request header gửi downstream;
- ghi cùng giá trị vào response header;
- giữ trong exchange attribute cho logging/tracing sau này.

Việc validate định dạng ngăn client chèn newline/log payload vào correlation
field.

## 11. Redis rate limiter

Route dùng `RequestRateLimiter` với Redis token-bucket:

```yaml
redis-rate-limiter.replenishRate: 30
redis-rate-limiter.burstCapacity: 60
redis-rate-limiter.requestedTokens: 1
```

- `replenishRate`: số token được bổ sung mỗi giây;
- `burstCapacity`: dung lượng bucket tối đa;
- `requestedTokens`: chi phí của mỗi request.

`PrincipalOrIpKeyResolver` chọn key:

- authenticated: `subject:<jwt-sub>`;
- anonymous: `ip:<remote-address>`;
- không có remote address: `ip:unknown`, không trả empty key để tránh bypass.

Redis giúp các replica Gateway dùng chung bucket. In-memory limiter sẽ sai khi
scale nhiều pod.

Kết quả trả các header `X-RateLimit-*`; khi hết token, Gateway trả HTTP 429 trước
khi downstream service bị gọi.

## 12. Route và traffic policy

Route `catalog-service` match:

- `/api/v1/catalog/**`;
- `/api/v1/admin/products/**`;
- `/api/v1/admin/brands/**`;
- `/api/v1/admin/categories/**`;
- `/api/v1/admin/catalog/**`.

Route `inventory-service` match:

- `/api/v1/inventory/**`;
- `/api/v1/admin/inventory/**`.

Route `cart-service` match:

- `/api/v1/cart`;
- `/api/v1/cart/**`.

Toàn bộ Cart route yêu cầu JWT hợp lệ. Gateway forward Bearer token để Cart
Service tự lấy `sub` và kiểm tra ownership lại theo defense in depth.

Route `payment-service-vnpay-ipn` chỉ match chính xác
`GET /api/v1/payments/vnpay/ipn`. Route này anonymous vì VNPay gọi server-to-server;
Payment Service bắt buộc xác minh HMAC-SHA512, terminal code, transaction reference và amount
trước khi cập nhật. Không mở wildcard `/api/v1/payments/**` công khai.

Route `payment-service-checkout` match `/api/v1/payments/braintree/**`, vẫn yêu cầu JWT, rate-limit
và giới hạn body 32 KiB. Đây là luồng demo mặc định: frontend gọi qua BFF, Gateway forward Bearer
token, còn Payment Service xác thực lại. Route VNPay IPN chỉ còn phục vụ adapter tùy chọn.

Route `payment-service-admin` match `/api/v1/admin/payments/**`, yêu cầu
`ORDER_MANAGER` hoặc `ESHOP_ADMIN`, rate-limit riêng và giới hạn body 32 KiB. Payment Service
xác minh lại JWT/role trước khi cho QUERYDR hoặc refund, nên Gateway không phải lớp bảo vệ duy nhất.

Gateway giữ nguyên path vì Catalog Controller đã dùng cùng public contract.

Các filter route:

- `RequestRateLimiter`: distributed rate limiting;
- `RequestSize maxSize=1MB`: chặn body quá lớn;
- `RemoveRequestHeader=Cookie`: không để cookie BFF rò xuống service;
- `RemoveResponseHeader=Set-Cookie`: downstream không được đặt browser cookie;
- `RemoveResponseHeader=Server`: giảm fingerprinting;
- `DedupeResponseHeader`: tránh header CORS trùng.

HTTP connect timeout là 3 giây và response timeout là 10 giây. Mỗi downstream service có
Resilience4j circuit breaker riêng; lỗi transport/timeout/HTTP 5xx trả fallback
`503 application/problem+json` kèm correlation ID. Gateway không cấu hình Retry filter vì retry
POST mù có thể tạo side effect trùng.

## 13. Problem Details

`SecurityProblemWriter` trả lỗi theo `application/problem+json`:

```json
{
  "type": "about:blank",
  "title": "Authentication required",
  "status": 401,
  "instance": "/api/v1/admin/products",
  "correlationId": "uuid"
}
```

- `401`: thiếu hoặc token không hợp lệ;
- `403`: đã xác thực nhưng không đủ role;
- `429`: vượt rate limit;
- `413`: request vượt giới hạn.

Không trả chi tiết chữ ký/token failure cho client để tránh lộ thông tin bảo mật.

## 14. Tương tác với BFF

BFF là caller chính của Gateway:

- không forward browser cookie;
- chỉ forward allowlisted headers;
- lấy access token từ Redis và gắn Bearer server-side;
- tạo UUID correlation ID mới cho request upstream;
- nhận lại correlation ID và rate-limit remaining;
- không expose access/refresh token trong response.

Gateway không thay thế BFF. BFF bảo vệ browser session và CSRF; Gateway bảo vệ
service routes và Bearer token.

## 15. Test và bằng chứng

Unit tests bao phủ:

- audience đúng/sai/config rỗng;
- realm role, scope, username fallback và malformed claim;
- Problem Details có/không correlation ID;
- correlation UUID preserve/replace/normalize;
- rate-limit key theo JWT subject, principal và IP.

Quality gate hiện tại:

- 20 tests pass;
- line coverage 92.11%;
- branch coverage 94.12%;
- JaCoCo gate tối thiểu 80% line và 70% branch.

Smoke test dùng Redis thật và upstream HTTP giả lập đã chứng minh:

- route trả 200 và giữ nguyên path;
- correlation ID tới được upstream và quay lại response;
- allowed origin nhận CORS header;
- origin lạ bị 403;
- burst 100 request cho kết quả 60 HTTP 200 và 40 HTTP 429;
- admin không token trả 401 Problem Details.

## 16. Service discovery và biến môi trường

Với profile `eureka`, Gateway và sáu backend service tự đăng ký instance bằng
`spring.application.name`. Gateway lấy danh sách instance từ Eureka Server. Spring
Cloud LoadBalancer dùng danh sách này để chọn đích HTTP cho route `lb://catalog-service`
và các route tương tự. Request đi từ Gateway tới instance được chọn. Eureka quản lý
registry và nhận heartbeat của các client.

Gateway khai báo route tường minh cho từng nhóm API, gồm cả các route admin và payment
callback. Các predicate, bộ lọc và JWT policy tiếp tục áp dụng trên các route đó.
Operations Overview cũng dùng LoadBalancer cho URI `lb://` khi gọi readiness của
backend. Mỗi lần kiểm tra phản ánh instance được chọn cho service đó.

Cart gọi Catalog và Inventory, Order gọi Cart bằng `RestClient` có load balancing trong
profile này. Các client dùng URL dạng `http://catalog-service`, trong đó hostname là
service ID. Khi profile `eureka` vắng mặt, các client dùng URL HTTP trực tiếp.
Xem [cách khởi động và kiểm tra registry](../../README.md#chạy-local).

| Variable | Ý nghĩa |
|---|---|
| `SERVER_PORT` | port Gateway |
| `EUREKA_DEFAULT_ZONE` | URL Eureka registry, mặc định `http://localhost:8761/eureka/` |
| `CATALOG_SERVICE_URI` | địa chỉ Catalog upstream |
| `INVENTORY_SERVICE_URI` | địa chỉ Inventory upstream |
| `CART_SERVICE_URI` | địa chỉ Cart upstream |
| `ORDER_SERVICE_URI` | địa chỉ Order upstream |
| `PAYMENT_SERVICE_URI` | địa chỉ Payment upstream |
| `NOTIFICATION_SERVICE_URI` | địa chỉ Notification upstream |
| `GATEWAY_REDIS_URL` | Redis cho distributed limiter |
| `KEYCLOAK_ISSUER_URI` | issuer bắt buộc |
| `KEYCLOAK_JWK_SET_URI` | endpoint public key |
| `GATEWAY_REQUIRED_AUDIENCE` | audience bắt buộc |
| `ESHOP_ALLOWED_ORIGINS` | exact CORS allowlist |
| `GATEWAY_RATE_REPLENISH` | refill rate |
| `GATEWAY_RATE_BURST` | burst capacity |

Secret không được hard-code trong repository. Gateway hiện không cần client
secret vì nó là Resource Server, không phải OAuth confidential client.

## 17. Mở rộng khi thêm service

Mỗi service mới cần thêm đồng thời:

1. service ID trên registry và URI cấu hình cho từng chế độ;
2. route path rõ ràng, không match quá rộng;
3. coarse role policy trong Security configuration;
4. request-size/rate-limit phù hợp;
5. route/security test;
6. downstream JWT authorization test.

Không dùng Gateway để orchestration checkout hoặc chứa Saga. Order Service mới là
nơi điều phối Order–Inventory–Payment.
