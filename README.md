# Payment Processing Service

Spring Boot 3 / Java 17 service that accepts an idempotent payment request, stores it with an outbox record, and returns `202 Accepted`. Kafka drives the payment lifecycle. RabbitMQ handles settlement work with bounded retry and a dead-letter queue.

```mermaid
flowchart LR
  Client --> API[Authenticated payment API]
  API --> DB[(PostgreSQL: payments + outbox)]
  DB --> Relay[Outbox relay]
  Relay --> Kafka[Kafka lifecycle events]
  Kafka --> Consumer[Payment consumer]
  Consumer --> DB
  Consumer --> Relay
  Relay --> Rabbit[RabbitMQ settlement queue]
  Rabbit --> Worker[Settlement worker]
  Worker --> Provider[Mock settlement provider]
  Worker --> DB
  Rabbit -. failed after 4 attempts .-> DLQ[Settlement DLQ]
```

## Local run

Start PostgreSQL, Kafka, and RabbitMQ:

```sh
docker compose up -d
```

Provide runtime secrets. Generate a 256-bit AES key with `openssl rand -base64 32`; the key must stay stable for data already encrypted with it. Use a secret manager and a planned key rotation process outside local development.

```sh
export DATABASE_PASSWORD=payment-local-only
export PAYMENT_USERNAME=admin
export PAYMENT_PASSWORD='change-this-local-password'
export PAYMENT_ENCRYPTION_KEY="$(openssl rand -base64 32)"
mvn spring-boot:run
```

The first Flyway migration creates the schema and indexes. Hibernate validates the mapped schema and does not modify it. For an existing database, review duplicate transaction references before applying the unique index migration; Flyway will stop if existing duplicates violate it.

Existing card ciphertext was produced by the old AES format and key. Back up and securely re-encrypt any retained card values before deploying this version; the new AES-GCM service does not read the legacy format. Since this service does not currently decrypt or send stored card data to a real provider, deleting legacy ciphertext may be preferable to retaining it.

Submit a payment with HTTP Basic authentication:

```sh
curl -i -u "$PAYMENT_USERNAME:$PAYMENT_PASSWORD" \
  -H 'Content-Type: application/json' \
  -d '{"transactionId":"order-123","cardNumber":"4111111111111111","cardHolderName":"Test User","expiryMonth":12,"expiryYear":2030,"cvv":"123","amount":12.50,"currency":"USD","merchantId":"merchant-1"}' \
  http://localhost:3000/api/payments/process
```

The response includes a payment ID and `Location` status URL. Reusing a transaction ID returns the existing payment. CVV is validated at the request boundary and is never persisted. `/api/**` requires authentication; payment history additionally requires the `ADMIN` role. The configured local user has that role.

## Reliability behavior

- Payment and `PAYMENT_INITIATED` outbox event are committed together. The relay retries broker delivery with capped exponential delay. Delivery is at least once, so consumers must remain idempotent.
- The lifecycle consumer only handles an `INITIATED` payment, uses optimistic locking, and enqueues completion and settlement records in the same database transaction as status changes.
- Settlement uses payment ID as its provider idempotency key. The listener retries up to four attempts with exponential backoff; failed messages go to `settlement.dlq`.
- A scheduled reconciliation check logs settlement-pending payments older than 15 minutes for operator review. The mock provider has no independent settlement ledger, so automatic provider-vs-database reconciliation needs a real provider adapter.
- The mock provider can be configured with `PAYMENT_SETTLEMENT_MOCK_FAILURE_RATE` and `PAYMENT_SETTLEMENT_MOCK_TIMEOUT_MS`; a Resilience4j circuit breaker opens after repeated provider failures.

## Verification and load test

`mvn verify` runs unit tests and a PostgreSQL Testcontainers concurrency test. The integration test is skipped when Docker is unavailable. GitHub Actions runs the same Maven verification on Java 17.

For local load testing, start the service and run:

```sh
k6 run -e PAYMENT_USERNAME="$PAYMENT_USERNAME" -e PAYMENT_PASSWORD="$PAYMENT_PASSWORD" k6/payment-load.js
```

The script records p95 request latency and error rate; its 500 ms threshold is a starting target, not a measured baseline. Capture the k6 summary for each environment and compare it with the same profile. To inspect query plans, run `EXPLAIN ANALYZE` against representative payment history, merchant history, and outbox pending queries before and after index changes.

## API

- `POST /api/payments/process` — authenticated, accepts payment and returns 202.
- `GET /api/payments/{paymentId}` — authenticated status lookup.
- `GET /api/payments/history` — ADMIN only.
- `GET /api/payments/health` — public liveness response. Actuator health is available at `/actuator/health`.
