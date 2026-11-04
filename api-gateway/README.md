# API Gateway

Reactive Spring Cloud Gateway used as the internal edge between the Next.js BFF
and Eshop services. It owns coarse-grained JWT authentication, CORS, rate limits,
correlation IDs and route policies. Business authorization remains enforced by
each downstream service as defense in depth.

## Local dependencies

- Keycloak issuer at `http://localhost:8081/realms/eshop-dev`;
- Redis at `redis://localhost:6379`;
- Catalog Service at `http://localhost:8082`.

```bash
mvn -pl api-gateway -am verify
mvn -pl api-gateway spring-boot:run
```
