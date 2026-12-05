# Notification Service

MVC/service-layer Kafka participant that deduplicates notification events in
PostgreSQL, renders versioned Vietnamese email templates, delivers through SMTP
(Mailpit locally, SES SMTP in a later environment), retries with exponential
backoff and publishes terminal failures to a Kafka DLT.

## Runtime flow

```text
Order/Payment Kafka event
        -> validate + render
        -> PostgreSQL delivery inbox (event_id PK, PENDING)
        -> scheduled worker + row lock
        -> SMTP send
           -> SENT
           -> retry 5s, 10s, 20s, 40s
           -> DEAD + eshop.notification.dlt.v1
```

Supported version-1 event types are `OrderConfirmed`, `PaymentSucceeded` and
`OrderCancelled`. Each event must include `recipientEmail` and `orderNumber` in
`data`; payment also requires non-negative `amount` and a three-letter
`currency`. Email body content is never written to application logs.

The consumer and delivery worker are disabled by default so local development
does not connect to Kafka or SMTP unexpectedly. Enable both only after the
topics, PostgreSQL and Mailpit/SMTP endpoint are ready.

Local Compose exposes Mailpit SMTP at `localhost:1025` and its captured-email UI
at `http://localhost:8025`. It never delivers demo messages to a real mailbox.

| Variable | Default |
|---|---|
| `SERVER_PORT` | `8087` |
| `NOTIFICATION_DB_URL` | `jdbc:postgresql://localhost:5437/notification` |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` |
| `NOTIFICATION_CONSUMER_ENABLED` | `false` |
| `NOTIFICATION_WORKER_ENABLED` | `false` |
| `ORDER_EVENTS_TOPIC` | `eshop.order.events.v1` |
| `NOTIFICATION_DLT_TOPIC` | `eshop.notification.dlt.v1` |
| `SMTP_HOST` / `SMTP_PORT` | `localhost` / `1025` |
| `SMTP_CONNECTION_TIMEOUT` | `5000` ms |
| `SMTP_READ_TIMEOUT` / `SMTP_WRITE_TIMEOUT` | `10000` / `10000` ms |

Order Service publishes enriched `PaymentSucceeded`, `OrderConfirmed` and
`OrderCancelled` events to the single order topic. Notification deliberately
does not consume the raw Payment topic because its Saga event omits recipient
PII.

SMTP socket timeouts bound each attempt. The worker remains the only retry layer and persists its
5s/10s/20s/40s backoff plus terminal DLT state, so a generic in-memory retry is deliberately not
stacked on top.

## Verification

```bash
mvn -pl notification-service -am clean verify
```

Current package-level evidence: 14 tests pass, the executable JAR is built,
line coverage is 95.95% (166/173), branch coverage is 78.45% (91/116), and both
repository quality gates pass.

Runtime evidence on 2026-11-13 additionally verifies Kafka ingestion through
PostgreSQL to Mailpit, replay deduplication, and the SMTP-failure `DEAD`/Kafka
DLT path. The test uses Mailpit only and does not send external email. Full
checkout across Order, Inventory and Payment remains a separate system E2E.
