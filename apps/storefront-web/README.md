# Storefront Web + BFF

Next.js App Router application that acts as the only browser-facing backend.
Keycloak access, refresh and ID tokens are stored in Redis; the browser receives
only an HMAC-signed opaque session identifier in an HttpOnly cookie.

## Authentication flow

1. `GET /api/auth/login` creates a one-time Redis transaction and redirects to Keycloak.
2. Keycloak returns an authorization code to `GET /api/auth/callback`.
3. The BFF verifies state, PKCE, nonce, issuer, audience and the ID-token signature.
4. Tokens and safe user claims are stored in Redis with idle and absolute expiry.
5. The browser receives `eshop-session` in development or `__Host-eshop-session` in production.
6. `POST /api/auth/logout` requires both a synchronizer CSRF token and a trusted Origin.

The BFF proxy is available at `/api/bff/{gateway-path}`. It adds the access token
server-side and never returns Keycloak tokens to browser JavaScript. It creates
`X-Correlation-ID` for each upstream request and exposes the Gateway correlation
and rate-limit response headers to its caller.

## Local configuration

Copy `.env.example` to `.env.local`, import `keycloak/eshop-dev-realm.json` into
the local Keycloak instance, retrieve the generated `storefront-bff` client
secret and set it as `KEYCLOAK_CLIENT_SECRET`. Never commit `.env.local`.

The compose stack mounts the `technology-eshop` login theme used by login,
registration, password reset, email verification and MFA/passkey pages. If the
realm was imported before the theme was added, select it under Realm settings →
Themes, or recreate only the local Keycloak data volume before re-importing.

Required dependencies:

- Keycloak at `http://localhost:8081`;
- Redis at `redis://localhost:6379`;
- API Gateway at `http://localhost:8080` once that application is implemented.

```bash
npm install
npm run web:dev
npm run web:verify
```

`web:verify` runs ESLint, strict TypeScript, Vitest coverage and the production build.

## Security properties

- Authorization Code flow with mandatory S256 PKCE;
- confidential Keycloak client;
- server-side Redis sessions and one-time OAuth transactions;
- HMAC-signed session and OAuth transaction cookies reject client-side tampering;
- `HttpOnly`, `Secure` in production, `SameSite=Lax`, host-only cookie;
- idle timeout 30 minutes and absolute timeout 8 hours by default;
- CSRF token plus Origin and `Sec-Fetch-Site` validation for unsafe requests;
- fixed API Gateway destination, request size limit and header allowlists;
- per-request CSP nonce, HSTS in production, nosniff, frame denial, referrer and permissions policies;
- access token refresh occurs only on the server.
