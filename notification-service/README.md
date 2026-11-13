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

| Variable | Default |
|---|---|
| `SERVER_PORT` | `8086` |
| `NOTIFICATION_DB_URL` | `jdbc:postgresql://localhost:5437/notification` |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` |
| `NOTIFICATION_CONSUMER_ENABLED` | `false` |
| `NOTIFICATION_WORKER_ENABLED` | `false` |
| `ORDER_EVENTS_TOPIC` | `eshop.order.events.v1` |
| `PAYMENT_EVENTS_TOPIC` | `eshop.payment.events.v1` |
| `NOTIFICATION_DLT_TOPIC` | `eshop.notification.dlt.v1` |
| `SMTP_HOST` / `SMTP_PORT` | `localhost` / `1025` |

Current integration gap: Order Service does not yet publish enriched
`OrderConfirmed`/`OrderCancelled` integration events containing recipient data.
Until that producer contract and a real Kafka/PostgreSQL/Mailpit E2E are added,
this service remains `IN PROGRESS`, not release-complete.

## Verification

```bash
mvn -pl notification-service -am clean verify
```

Current package-level evidence: 14 tests pass, the executable JAR is built,
line coverage is 95.95% (166/173), branch coverage is 78.45% (91/116), and both
repository quality gates pass. This does not claim real SMTP/Kafka delivery.
