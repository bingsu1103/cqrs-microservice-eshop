# Software release readiness

This document separates reproducible automated evidence from checks that require a real external sandbox account.

## Automated gate

Run from a clean checkout with Docker available:

```bash
./scripts/verify-software.sh
```

The command validates Compose, runs all backend unit/integration tests with Testcontainers and enforces the per-module JaCoCo gates (80% line, 70% branch), then runs the storefront lint, typecheck, tests, coverage gate, and production build.

The backend reactor also includes `system-tests`. Its Order–Inventory–Payment scenario starts real
Kafka, three PostgreSQL databases, and MongoDB; verifies the paid-order happy path and the
insufficient-stock compensation path. Only the external Braintree SDK port is replaced by a
test-only bean, so this is system evidence for the internal Saga, not provider-sandbox evidence.

To run only that scenario:

```bash
mvn -pl system-tests -am \
  -Dtest=OrderPaymentKafkaSystemTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

The three services used by this test keep their standard jar as the Maven dependency artifact and
attach the runnable Spring Boot artifact as `*-exec.jar`. This lets a clean multi-module `verify`
compile the downstream system-test module without unpacking `BOOT-INF`.

## Braintree Sandbox gate

Status on 2026-11-13: **BLOCKED / NOT DONE**. No sandbox credential or verified VND merchant
account is available in the local environment. This item is deliberately deferred and must not be
reported as passed from the provider stub used by automated tests.

Use only a Braintree **Sandbox** account. Copy the variable names from `.env.sandbox.example` into an untracked local environment file or export them in the current shell. Real values must never be committed.

Required evidence before Phase 4 can be marked `DONE`:

- Hosted Fields loads using a sandbox client token;
- a Braintree sandbox test nonce/card completes the Order → Payment → Inventory confirm flow through Kafka;
- duplicate submission/webhook does not double-charge;
- rejected payment and timeout paths compensate the inventory reservation;
- refund and reconciliation operate against the same sandbox transaction;
- the configured merchant account accepts VND, otherwise the provider gate must remain blocked.

The automated test suite mocks the provider port to verify domain behavior. That evidence is intentionally not labeled as an external-provider E2E.

## Distributed tracing

All Spring services include the Spring Boot OpenTelemetry starter. HTTP propagation uses the auto-configured `RestClient.Builder`; Kafka listener/template observation is enabled for event-producing services. OTLP export is disabled by default so local tests do not require a collector.

To export traces to a local collector:

```bash
OTEL_EXPORT_ENABLED=true \
OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:4318 \
TRACING_SAMPLING_PROBABILITY=1.0 \
mvn -pl order-service spring-boot:run
```

Collector/Tempo deployment and a visual HTTP → Kafka trace remain Phase 9 runtime evidence, not evidence produced by merely adding the libraries.

## Current boundary

The Order, Inventory, and Payment source plus their internal Kafka Saga can be completed and
verified in this repository. The only unfinished Payment evidence is the external Braintree
Sandbox gate above. Container/GitOps/K3s work starts only after the software release gate and the
deployment-profile decisions in the backlog are accepted.
