# Targeted Resilience Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add bounded, observable circuit-breaker, timeout, and safe-retry behavior to every synchronous remote dependency without retrying non-idempotent work.

**Architecture:** Resilience4j registries protect direct blocking callers; Spring Cloud Gateway uses the reactive circuit-breaker filter. Retry is limited to Cart GET dependencies and Order's read-only validation call. Payment and notification retain their authoritative reconciliation and persistent retry workflows.

**Tech Stack:** Java 21, Spring Boot 4.1.2, Spring Cloud 2025.1.4, Spring Cloud CircuitBreaker, Resilience4j, JUnit 6, MockRestServiceServer, Actuator/Micrometer.

**Spec:** `docs/superpowers/specs/2026-11-18-targeted-resilience-design.md`

## Global Constraints

- Public REST contracts and Kafka Saga topology must not change.
- Never retry payment sale/refund, Kafka/outbox/inbox work, database calls, or the notification worker.
- Only dependency-unavailable failures are retryable; HTTP 4xx and business rejections are not.
- No fallback may fabricate catalog, stock, checkout, or payment success.
- All circuit breakers expose metrics through existing Actuator/Prometheus endpoints.

## Review Focus

- A downstream 404 must not be retried or counted as a dependency outage.
- A transient 5xx must make exactly two total attempts on safe Cart/Order operations.
- An open circuit must prevent the downstream transport from being invoked.
- A payment sale/refund failure must make exactly one provider SDK call.
- Gateway fallback must be a `503 application/problem+json` response carrying the correlation ID.

---

### Task 1: Gateway circuit breaking and fallback

**Files:**
- Modify: `api-gateway/pom.xml`
- Modify: `api-gateway/src/main/resources/application.yml`
- Create: `api-gateway/src/main/java/com/ngogia/eshop/gateway/resilience/DownstreamFallbackController.java`
- Test: `api-gateway/src/test/java/com/ngogia/eshop/gateway/resilience/DownstreamFallbackControllerTest.java`

**Interfaces:**
- Consumes: existing route IDs, `X-Correlation-ID`, Spring Cloud Gateway circuit-breaker exception attribute.
- Produces: `Mono<ResponseEntity<ProblemDetail>> unavailable(ServerWebExchange)` and named breakers for each downstream service.

- [x] Write a failing controller test asserting status 503, problem content type, and correlation ID.
- [x] Run the focused test and verify RED because the fallback controller does not exist.
- [x] Add the reactive Resilience4j starter, controller, route filters, and breaker properties without a Retry filter.
- [x] Run the focused test and Gateway suite; verify GREEN.
- [x] Commit the independently working Gateway hardening.

### Task 2: Cart safe retries and circuit breakers

**Files:**
- Modify: `cart-service/pom.xml`
- Modify: `cart-service/src/main/resources/application.yml`
- Modify: `cart-service/src/main/java/com/ngogia/eshop/cart/client/CatalogClient.java`
- Modify: `cart-service/src/main/java/com/ngogia/eshop/cart/client/InventoryClient.java`
- Test: `cart-service/src/test/java/com/ngogia/eshop/cart/client/DownstreamClientsTest.java`

**Interfaces:**
- Consumes: `CircuitBreakerRegistry`, `RetryRegistry`, existing `RestClient` beans and domain exceptions.
- Produces: resilient `getActiveProduct(UUID)` and `availability(UUID)` preserving their current result/error contracts.

- [x] Add failing tests proving one retry for 5xx and no retry for 404.
- [x] Run focused tests and verify RED because each method currently attempts once.
- [x] Add Resilience4j dependencies/configuration and decorate only dependency-unavailable calls.
- [x] Add an open-circuit test proving no third transport invocation.
- [x] Run the focused test and Cart suite; verify GREEN.
- [x] Commit Cart resilience.

### Task 3: Order cart-validation timeout and resilience

**Files:**
- Modify: `order-service/pom.xml`
- Modify: `order-service/src/main/resources/application.yml`
- Create: `order-service/src/main/java/com/ngogia/eshop/order/config/DownstreamClientConfiguration.java`
- Modify: `order-service/src/main/java/com/ngogia/eshop/order/command/client/CartClient.java`
- Test: `order-service/src/test/java/com/ngogia/eshop/order/command/client/CartClientTest.java`

**Interfaces:**
- Consumes: qualified `cartRestClient`, `CircuitBreakerRegistry`, `RetryRegistry`.
- Produces: existing `validate(String bearerToken, String correlationId)` contract with 2-second connect, 5-second read, one retry for dependency unavailability, and circuit breaking.

- [x] Add a failing test proving a transient 5xx is retried once and succeeds.
- [x] Run the focused test and verify RED.
- [x] Add the bounded RestClient bean and resilience decoration.
- [x] Add a no-retry test for client/business rejection and an open-circuit test.
- [x] Run the focused test and Order suite; verify GREEN.
- [x] Commit Order resilience.

### Task 4: Payment provider timeouts and circuit breakers

**Files:**
- Modify: `payment-service/pom.xml`
- Modify: `payment-service/src/main/resources/application.yml`
- Modify: `payment-service/src/main/java/com/ngogia/eshop/payment/config/BraintreeConfiguration.java`
- Create: `payment-service/src/main/java/com/ngogia/eshop/payment/config/PaymentProviderClientConfiguration.java`
- Modify: `payment-service/src/main/java/com/ngogia/eshop/payment/gateway/BraintreeSdkClient.java`
- Modify: `payment-service/src/main/java/com/ngogia/eshop/payment/gateway/VnpayTransactionClient.java`
- Test: `payment-service/src/test/java/com/ngogia/eshop/payment/config/BraintreeConfigurationTest.java`
- Test: `payment-service/src/test/java/com/ngogia/eshop/payment/gateway/BraintreeSdkClientTest.java`
- Test: `payment-service/src/test/java/com/ngogia/eshop/payment/gateway/VnpayTransactionClientTest.java`

**Interfaces:**
- Consumes: provider-specific circuit breakers, configured Braintree SDK and VNPay `RestClient`.
- Produces: bounded, circuit-broken provider calls with no synchronous retry.

- [x] Add failing tests for Braintree timeout values and open-circuit single-attempt behavior.
- [x] Run focused tests and verify RED.
- [x] Configure Braintree connect/read timeout and decorate SDK calls with one provider breaker.
- [x] Add failing VNPay open-circuit/no-retry test, then configure its bounded RestClient and breaker.
- [x] Run payment tests; verify GREEN and provider call count remains one.
- [x] Commit Payment resilience.

### Task 5: SMTP timeout, plan status, and complete verification

**Files:**
- Modify: `notification-service/src/main/resources/application.yml`
- Modify: `docs/00-master-plan.md`
- Modify: `docs/03-delivery-backlog.md`
- Modify: `docs/services/00-service-implementation-order.md`
- Modify: `docs/software-release-readiness.md`
- Modify: service explanation/README files touched by the new configuration.
- Test: configuration loading and existing notification worker tests.

**Interfaces:**
- Consumes: Spring Mail socket properties and existing persistent notification retry/DLT flow.
- Produces: bounded SMTP waits and documentation that distinguishes completed source hardening from external sandbox/runtime evidence.

- [x] Add a failing configuration assertion for SMTP connection/read/write timeouts.
- [x] Add timeout properties without adding retry or circuit-breaker layers to the worker.
- [x] Update plans, status, configuration tables, and operational guidance.
- [x] Run all affected module tests and `./scripts/verify-software.sh` with Docker.
- [x] Review the final diff against the spec and commit the completed hardening.

### Task 6: Independent review corrections

- [x] Classify Cart transport, 4xx, and business failures inside the protected call.
- [x] Restrict Order retry to transport/5xx failures and exclude decode/client failures.
- [x] Disable Gateway's default one-second TimeLimiter, preserve the original raw path, and cover standard 5xx responses.
- [x] Exclude provider client rejections from outage statistics and disable transparent Braintree POST replay.
- [x] Add focused timeout factory and review-regression tests.
- [x] Run the complete Docker-backed software verification gate after the corrections.
- [x] Commit the review corrections as an independently auditable phase.
