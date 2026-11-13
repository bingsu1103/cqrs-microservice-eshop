# Software release readiness

This document separates reproducible automated evidence from checks that require a real external sandbox account.

## Automated gate

Run from a clean checkout with Docker available:

```bash
./scripts/verify-software.sh
```

The command validates Compose, runs all backend unit/integration tests with Testcontainers and enforces the per-module JaCoCo gates (80% line, 70% branch), then runs the storefront lint, typecheck, tests, coverage gate, and production build.

## Braintree Sandbox gate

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

The software source and automated quality gates can be completed in this repository. Provider E2E requires sandbox credentials; container/GitOps/K3s work starts only after the software release gate and the deployment-profile decisions in the backlog are accepted.
