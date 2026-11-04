# Giải thích Identity, Keycloak và Next.js BFF

## 1. Mục tiêu kiến trúc

Identity của hệ thống gồm hai thành phần:

- Keycloak quản lý user, credential, login UI, role và OIDC token;
- Next.js BFF quản lý browser session, PKCE callback, CSRF và gọi backend thay
  cho browser.

```mermaid
flowchart LR
    Browser -->|opaque HttpOnly cookie| BFF[Next.js BFF]
    BFF -->|Authorization Code + PKCE| KC[Keycloak]
    BFF -->|tokens/session| REDIS[(Redis)]
    BFF -->|Bearer access token| GW[API Gateway]
    GW --> SERVICES[Backend services]
```

Browser không nhận access token, refresh token hoặc ID token. Token chỉ tồn tại
trong server-side Redis session.

## 2. Vì sao dùng BFF

Nếu frontend SPA tự giữ token trong `localStorage`, XSS có thể đọc token. Với mô
hình BFF:

- JavaScript chỉ biết user claims an toàn;
- session cookie là opaque identifier, không phải JWT;
- cookie có `HttpOnly` nên JavaScript không đọc được;
- refresh token không đi qua browser network response;
- BFF áp dụng CSRF trước mọi mutation;
- BFF chỉ gọi một API Gateway origin cố định.

BFF không lưu password. Password, MFA và reset-password thuộc Keycloak.

## 3. Cây thư mục liên quan

```text
apps/storefront-web/
├── keycloak/
│   └── eshop-dev-realm.json
├── src/
│   ├── app/
│   │   ├── api/auth/
│   │   │   ├── login/route.ts
│   │   │   ├── callback/route.ts
│   │   │   ├── session/route.ts
│   │   │   ├── csrf/route.ts
│   │   │   └── logout/route.ts
│   │   ├── api/bff/[...path]/route.ts
│   │   └── auth/error/page.tsx
│   ├── components/auth-controls.tsx
│   ├── lib/
│   │   ├── config.ts
│   │   ├── cookies.ts
│   │   ├── csrf.ts
│   │   ├── oidc.ts
│   │   ├── random.ts
│   │   ├── redis.ts
│   │   ├── request-session.ts
│   │   └── session.ts
│   └── proxy.ts
├── .env.example
└── README.md
```

## 4. Keycloak realm

`eshop-dev-realm.json` tạo realm `eshop-dev` dành cho local development.

Realm bật:

- self-registration;
- email verification;
- reset password;
- brute-force protection;
- remember-me;
- WebAuthn passwordless policy sẵn cho mở rộng.

`sslRequired=none` chỉ phù hợp local import qua HTTP. Production phải dùng TLS và
không giữ cấu hình này.

### Realm roles

| Role | Mục đích |
|---|---|
| `customer` | khách hàng |
| `catalog-manager` | quản trị catalog |
| `inventory-manager` | điều chỉnh tồn kho |
| `order-manager` | quản lý order |
| `eshop-admin` | quản trị toàn hệ thống |

### Confidential client

Client `storefront-bff` có:

- `publicClient=false`;
- Authorization Code flow bật;
- Direct Access Grant tắt;
- Implicit Flow tắt;
- PKCE method S256;
- redirect URI chính xác về `/api/auth/callback`;
- web origin local chính xác;
- client secret do Keycloak sinh khi import.

Client secret chỉ được đặt trong environment của BFF, không commit vào Git và
không gửi xuống browser.

### Protocol mappers

Realm import khai báo mapper trực tiếp trên client để file tự chứa, không phụ
thuộc client scope có sẵn trong một Keycloak installation cụ thể.

Mapper thêm các claim:

- `realm_access.roles`;
- `preferred_username`;
- `email`;
- full name;
- audience `api-gateway` trong access token.

Audience giúp Gateway từ chối token được phát cho resource khác.

## 5. Login flow đầy đủ

```mermaid
sequenceDiagram
    actor U as User Browser
    participant L as GET /api/auth/login
    participant R as Redis
    participant K as Keycloak
    participant C as GET /api/auth/callback

    U->>L: login?returnTo=/account
    L->>L: state + nonce + PKCE verifier
    L->>R: SET oauth:id transaction TTL 600s
    L-->>U: signed HttpOnly oauth cookie + 307
    U->>K: authorization request + code_challenge
    K->>U: login UI
    U->>K: credential
    K-->>U: redirect callback?code&state
    U->>C: code + state + signed oauth cookie
    C->>R: consume/delete oauth transaction
    C->>K: exchange code + verifier + client secret
    K-->>C: access + refresh + ID token
    C->>C: verify signature/issuer/audience/nonce
    C->>R: SET session:id tokens + safe claims
    C-->>U: signed HttpOnly session cookie + redirect
```

## 6. `/api/auth/login`

Login route:

1. đọc `returnTo` và chỉ chấp nhận local absolute path;
2. tạo OAuth transaction có `state`, `nonce`, `codeVerifier`;
3. lưu transaction trong Redis 600 giây;
4. tính S256 `code_challenge` từ verifier;
5. redirect browser sang Keycloak;
6. đặt OAuth transaction cookie đã ký HMAC.

`state` chống login CSRF. `nonce` ràng buộc ID token với login attempt. PKCE ngăn
authorization code bị dùng nếu code bị đánh cắp mà không có verifier.

## 7. `/api/auth/callback`

Callback thực hiện:

- xác minh signed OAuth cookie;
- yêu cầu `code` và `state`;
- consume transaction một lần rồi xóa khỏi Redis;
- so sánh state bằng timing-safe comparison;
- đổi code lấy token tại Keycloak;
- xác minh ID token bằng JWKS;
- kiểm tra issuer, client audience và nonce;
- tạo server-side session mới với ID ngẫu nhiên;
- đặt signed opaque session cookie;
- xóa OAuth cookie dù thành công hay lỗi.

OAuth transaction bị consume một lần giúp callback replay không tạo session mới.

## 8. Server-side session

`ServerSession` lưu trong Redis:

```text
session:<random-id> -> {
  accessToken,
  refreshToken,
  idToken,
  accessTokenExpiresAt,
  refreshTokenExpiresAt,
  createdAt,
  lastSeenAt,
  csrfHash,
  safe user claims
}
```

Browser cookie chỉ chứa:

```text
<random-session-id>.<HMAC-SHA256-signature>
```

Chữ ký HMAC ngăn browser sửa session identifier tùy ý. Random ID có entropy cao
và session fixation được tránh bằng ID mới sau callback.

### Timeout

- idle timeout mặc định: 30 phút;
- absolute timeout mặc định: 8 giờ;
- Redis TTL luôn là giá trị nhỏ hơn giữa idle window và absolute remaining;
- session quá hạn bị xóa;
- refresh token quá hạn làm session mất hiệu lực.

Mỗi lần đọc session hợp lệ, `lastSeenAt` và TTL được cập nhật nhưng không thể kéo
dài vượt absolute timeout.

## 9. Cookie security

Development dùng:

```text
eshop-session
eshop-oauth
```

Production dùng:

```text
__Host-eshop-session
__Host-eshop-oauth
```

Thuộc tính:

- `HttpOnly`: JavaScript không đọc được;
- `Secure` ở production: chỉ gửi qua HTTPS;
- `SameSite=Lax`: giảm cross-site request và vẫn cho top-level OIDC redirect;
- `Path=/`;
- không có `Domain`: host-only;
- prefix `__Host-` ép Secure, Path=/ và không Domain trên browser hỗ trợ.

Không dùng `SameSite=Strict` vì có thể làm hỏng redirect trở về từ Identity
Provider. Không dùng `SameSite=None` nếu không có nhu cầu cross-site cookie.

## 10. Session endpoint

`GET /api/auth/session` trả duy nhất:

```json
{
  "authenticated": true,
  "user": {
    "subject": "...",
    "username": "...",
    "email": "...",
    "name": "...",
    "roles": ["customer"]
  }
}
```

Response không chứa session ID, access token, refresh token hoặc ID token.

Nếu access token sắp hết hạn, BFF dùng refresh token server-side để lấy token mới
và cập nhật cùng Redis session.

## 11. CSRF protection

Cookie tự động được browser gửi, vì vậy mọi mutation qua BFF phải chống CSRF.

`GET /api/auth/csrf`:

1. yêu cầu session hợp lệ;
2. tạo random CSRF token;
3. lưu SHA-256 hash trong Redis session;
4. trả raw token cho frontend memory.

Mutation và logout yêu cầu:

- header `X-CSRF-Token` khớp hash bằng timing-safe comparison;
- `Origin` đúng `APP_BASE_URL`;
- `Sec-Fetch-Site` không phải `cross-site`.

Token raw không lưu trong cookie. Đây là synchronizer-token pattern.

## 12. Logout

`POST /api/auth/logout`:

1. kiểm tra trusted mutation và CSRF;
2. xóa session khỏi Redis;
3. expire browser session cookie;
4. gọi Keycloak end-session endpoint nếu có ID token;
5. local logout vẫn có hiệu lực nếu Keycloak tạm thời không phản hồi.

Local session deletion là authoritative cho ứng dụng. Không giữ user đăng nhập chỉ
vì remote logout gặp lỗi mạng.

## 13. BFF proxy

Route `/api/bff/[...path]` là đường browser gọi backend.

Luồng:

1. validate path, từ chối empty, `.`, `..` và backslash;
2. chỉ tạo URL từ `API_GATEWAY_URL` cố định;
3. GET/HEAD có thể anonymous;
4. mutation bắt buộc session và CSRF;
5. giới hạn request body 1 MiB;
6. chỉ forward allowlisted request headers;
7. gắn Bearer access token server-side nếu có session;
8. tạo `X-Correlation-ID` UUID;
9. timeout upstream sau 10 giây;
10. chỉ trả allowlisted response headers.

Không nhận full upstream URL từ client nên tránh open proxy và SSRF.

### Header allowlist

Request có thể forward:

- `Accept`;
- `Content-Type`;
- `Idempotency-Key`;
- `If-None-Match`.

Response có thể forward:

- cache/content type;
- ETag;
- Location;
- Retry-After;
- correlation ID;
- rate-limit remaining.

Cookie, Keycloak token và arbitrary upstream headers không được phản chiếu.

## 14. Refresh token

`requireFreshSession()` kiểm tra:

- session tồn tại;
- refresh token chưa quá hạn;
- nếu access token còn dưới 30 giây thì refresh;
- refresh thành công cập nhật Redis;
- refresh thất bại xóa session và yêu cầu login lại.

Refresh được thực hiện trước khi gửi request tới Gateway, giúp backend không nhận
token sắp hết hạn.

## 15. Security headers

`proxy.ts` tạo CSP nonce riêng cho mỗi request và áp dụng:

- Content-Security-Policy;
- HSTS ở production;
- `X-Content-Type-Options: nosniff`;
- frame denial;
- Referrer Policy;
- Permissions Policy.

Nonce cho phép Next.js script hợp lệ chạy mà không mở `unsafe-inline` rộng.

## 16. Cấu hình environment

| Variable | Vai trò |
|---|---|
| `APP_BASE_URL` | canonical BFF origin |
| `API_GATEWAY_URL` | fixed upstream Gateway |
| `KEYCLOAK_ISSUER` | OIDC issuer |
| `KEYCLOAK_CLIENT_ID` | confidential client ID |
| `KEYCLOAK_CLIENT_SECRET` | secret lấy sau realm import |
| `REDIS_URL` | session/OAuth store |
| `SESSION_SECRET` | HMAC secret ít nhất 32 ký tự |
| `SESSION_IDLE_SECONDS` | idle window |
| `SESSION_ABSOLUTE_SECONDS` | maximum lifetime |

`config.ts` fail fast nếu URL không hợp lệ, secret thiếu hoặc timeout không hợp
lệ. `.env.local` bị Git ignore.

## 17. Ý nghĩa các kỹ thuật chính

| Kỹ thuật | Mục đích |
|---|---|
| Authorization Code | browser không trực tiếp đổi password lấy token |
| PKCE S256 | ràng buộc authorization code với login initiator |
| state | chống login CSRF |
| nonce | chống ID-token replay/substitution |
| JWKS verification | xác minh chữ ký token bằng public key Keycloak |
| Redis session | token không nằm trong browser và scale nhiều BFF replica |
| HMAC cookie | phát hiện identifier bị sửa |
| HttpOnly | giảm token/session theft qua XSS |
| SameSite=Lax | giảm CSRF nhưng giữ OIDC redirect |
| synchronizer CSRF | bảo vệ mutation xác thực bằng cookie |
| fixed upstream | chống SSRF/open proxy |
| header allowlist | giảm credential/header leakage |

## 18. Test và bằng chứng

BFF hiện có 28 automated tests, kiểm tra:

- config validation;
- cookie production/development;
- OIDC URL, PKCE và return path;
- Redis session idle/absolute expiry;
- OAuth transaction one-time consume;
- refresh token success/failure;
- CSRF token, Origin và Fetch Metadata;
- signed opaque cookie tampering.

Coverage hiện tại:

- statements 91.39%;
- branches 85.86%;
- functions 86.36%;
- lines 92.70%.

Smoke tests thực tế đã xác nhận:

- Keycloak 26.8.1 realm import thành công;
- discovery endpoint trả issuer/auth/token endpoint đúng;
- confidential client và secret được tạo;
- Authorization endpoint hiển thị login page;
- login route tạo S256 challenge, state và nonce;
- signed OAuth cookie có Secure/HttpOnly/SameSite=Lax;
- Redis có one-time OAuth transaction;
- unauthenticated session endpoint không lộ token.

## 19. Ranh giới trách nhiệm

Keycloak chịu trách nhiệm:

- password và credential;
- login/MFA/reset password;
- identity lifecycle;
- realm role;
- phát hành và ký token.

BFF chịu trách nhiệm:

- browser session;
- OIDC flow orchestration;
- server-side token storage/refresh;
- CSRF boundary;
- safe backend proxy.

Gateway chịu trách nhiệm:

- Resource Server JWT validation;
- route authorization;
- rate limiting và traffic policy.

Business service chịu trách nhiệm:

- ownership và domain authorization;
- invariant/transaction;
- dữ liệu nghiệp vụ.

Không đưa address book, order profile hoặc payment data vào Keycloak. Nếu cần
customer profile nghiệp vụ ở phase sau, tạo bounded context riêng.

## 20. Production hardening còn thuộc phase infrastructure

- Keycloak hostname cố định và TLS bắt buộc;
- rotate client/session secret qua secret manager;
- Keycloak admin không public;
- Redis authentication/TLS/backup phù hợp;
- realm/client tách dev và production;
- ingress overwrite forwarded headers;
- network policy chỉ cho BFF gọi Gateway và BFF/Keycloak gọi Redis cần thiết;
- MFA cho admin;
- audit login/admin event và alert brute-force;
- không dùng `sslRequired=none` ngoài local.
