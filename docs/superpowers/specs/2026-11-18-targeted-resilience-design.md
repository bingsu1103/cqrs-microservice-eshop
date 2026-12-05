# Targeted Resilience Design

## Intent

Complete the Phase 5 resilience hardening already selected by the master plan without changing the REST/Kafka service boundaries. Protect each synchronous outbound dependency from slow or unavailable downstreams while preserving the existing idempotency, outbox, inbox, reconciliation, and notification retry semantics.

## Goals

- Bound every synchronous outbound HTTP or SMTP wait with explicit connect/read timeouts.
- Fail fast after repeated transient downstream failures using circuit breakers at direct callers.
- Retry only safe reads and the read-only cart validation operation, with one additional attempt and bounded backoff.
- Publish circuit breaker and retry metrics through the existing Actuator/Micrometer stack.
- Prove retry classification, open-circuit behavior, timeout configuration, and non-retry payment behavior with automated tests.

## Non-goals

- No REST-to-gRPC migration.
- No generic retry around Kafka producers, outbox relays, inbox consumers, database calls, payment sale/refund operations, or the notification delivery worker.
- No fallback data that could make checkout, stock, or payment status appear successful when an authority is unavailable.
- No change to public API contracts or Saga topology.

## Selected approach

Use Resilience4j at direct synchronous callers. Gateway routes get reactive circuit breaking but no automatic retry. Cart's Catalog and Inventory GET clients and Order's read-only cart validation get one retry for transport errors and HTTP 5xx only; HTTP 4xx and business rejections are never retried. Payment provider operations receive explicit transport timeouts and circuit breaking, while sale/refund remain single-attempt and reconciliation handles uncertain outcomes. SMTP receives explicit socket timeouts and keeps its existing persistent database-backed retry/DLT flow.

## Alternatives considered

1. **Timeout only:** smallest change but does not fail fast during sustained outages and does not satisfy the planned circuit-breaker fault-test gate.
2. **Gateway-only resilience:** protects the edge but not Cart-to-Catalog/Inventory, Order-to-Cart, payment provider, or SMTP calls.
3. **Global retries:** rejected because it can amplify incidents and duplicate non-idempotent side effects.

## Policies

### Gateway

- Keep the existing 3-second connect and 10-second response timeouts.
- Disable Spring Cloud CircuitBreaker's default one-second `TimeLimiter`; the Gateway HTTP client owns the 10-second response deadline.
- Use a separate circuit breaker per downstream service route group.
- Count transport errors, timeouts, and HTTP 5xx; ignore HTTP 4xx.
- Return `503 application/problem+json` with the correlation ID when open or unavailable.
- Do not configure the Gateway Retry filter.

### Cart to Catalog and Inventory

- Keep 2-second connect and 5-second read timeouts.
- Use separate circuit breakers for Catalog and Inventory.
- Retry once after a short bounded backoff only for dependency-unavailable failures.
- Do not retry 404 or domain errors such as unavailable SKU/product.

### Order to Cart

- Add 2-second connect and 5-second read timeouts.
- Circuit-break the cart validation dependency.
- Retry once only because `/cart/validate` is read-only even though its HTTP method is POST.
- Continue mapping final dependency failure to the existing checkout rejection contract.

### Payment providers

- Add explicit connect/read timeouts to Braintree and the VNPay HTTP client.
- Use a circuit breaker per provider adapter.
- Do not automatically retry client-token, sale, refund, query, or reconciliation calls in the synchronous adapter. Workflow reconciliation remains authoritative for uncertain sale/refund outcomes.
- Disable the JDK's transparent `HttpURLConnection` POST replay before Braintree starts, so one SDK call cannot become two wire-level mutations after a dropped response.
- Ignore provider 4xx/not-found responses in outage circuit statistics while still surfacing them as provider failures to the caller.
- Preserve stable provider request keys and provider-query recovery.

### Notification SMTP

- Set connection, read, and write socket timeouts.
- Keep the database-backed exponential retry and terminal DLT behavior unchanged.
- Do not wrap SMTP with another retry layer or circuit breaker.

## Default circuit breaker settings

- Count-based sliding window: 20 calls.
- Minimum calls before evaluation: 10.
- Failure-rate threshold: 50%.
- Slow-call threshold: 50%.
- Slow-call duration: 5 seconds.
- Open-state wait: 20 seconds.
- Half-open permitted calls: 3.

These values remain configuration properties so load/fault evidence can tune them without code changes.

## Error handling and observability

- Preserve downstream/business exception distinctions so 4xx responses do not poison circuit statistics.
- Expose Resilience4j metrics through Prometheus alongside existing HTTP/Kafka telemetry.
- Keep correlation IDs on Gateway problem responses and outbound calls.
- Never report stale or fabricated stock/payment success as a fallback.

## Verification

- Unit tests prove one retry for transient safe calls and zero retry for 4xx/business failures.
- Circuit-breaker tests prove calls are short-circuited after the configured threshold.
- Configuration tests prove Gateway, Order, VNPay, Braintree, and SMTP waits are bounded.
- Payment tests prove sale/refund invoke the provider at most once per synchronous request.
- Module tests and the full software verification gate remain green.
