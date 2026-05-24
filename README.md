# Idempotency-Gateway

## Overview

Idempotency-Gateway is a Spring Boot service that mimics a payment processor and protects clients from double-charging when the same payment request is retried due to network failures or timeouts.

The API accepts a payment request with an `Idempotency-Key` header and stores the first successful response. Any follow-up request with the same key and the same payload returns the cached response immediately, along with `X-Cache-Hit: true`.

If the same key is reused with a different payload, the service rejects the request to preserve data integrity.

## Architecture Diagram

```mermaid
flowchart TD
    A[Client sends POST /process-payment] --> B{Has Idempotency-Key?}
    B -->|No| C[400 Bad Request: Missing Idempotency-Key]
    B -->|Yes| D[Lookup key in in-memory store]
    D -->|Key not found| E[Create in-flight record]
    E --> F[Simulate payment processing]
    F --> G[Store response + status]
    G --> H[Return 201 Created + response]
    D -->|Key found and payload matches| I[Return cached response]
    I --> J[Add header X-Cache-Hit: true]
    D -->|Key found and payload differs| K[409 Conflict: Idempotency key already used for a different request body]
```

## What the service does

- Accepts `POST /process-payment`
- Requires `Idempotency-Key` header
- Stores the first successful payment result
- Replays the same response for duplicate requests
- Rejects conflicting payloads for the same key
- Protects in-flight requests so identical retries do not start a second processing flow
- Cleans up completed records after a TTL window

## Developer's Choice Feature

### TTL-based record cleanup

To keep the in-memory store safe for real-world usage, the service automatically removes completed idempotency records after a short retention window. This reduces memory growth while still allowing repeat requests to be detected during the normal retry window.

### Why this matters

- Prevents unbounded memory usage in long-running services
- Keeps replay protection active for near-term retries
- Preserves the correctness of idempotency behavior without needing an external database

## Setup Instructions

### Prerequisites

- Java 17+
- Maven 3.8+

### Run locally

```bash
mvn clean package
mvn spring-boot:run
```

The service starts on port `8080` by default.

## API Documentation

### POST /process-payment

#### Headers

- `Idempotency-Key` (required): unique string for the request
- `Content-Type: application/json`

#### Request body

```json
{
  "amount": 100,
  "currency": "RWF"
}
```

#### First successful request

```http
POST /process-payment
Idempotency-Key: payment-001
Content-Type: application/json
```

```json
{
  "amount": 100,
  "currency": "RWF"
}
```

Response:

```http
HTTP/1.1 201 Created
Content-Type: application/json
```

```json
{
  "status": "Charged 100 RWF"
}
```

#### Duplicate replay

```http
POST /process-payment
Idempotency-Key: payment-001
Content-Type: application/json
```

```json
{
  "amount": 100,
  "currency": "RWF"
}
```

Response:

```http
HTTP/1.1 201 Created
X-Cache-Hit: true
Content-Type: application/json
```

```json
{
  "status": "Charged 100 RWF"
}
```

#### Conflict on different payload

```http
POST /process-payment
Idempotency-Key: payment-001
Content-Type: application/json
```

```json
{
  "amount": 500,
  "currency": "RWF"
}
```

Response:

```http
HTTP/1.1 409 Conflict
Content-Type: application/json
```

```json
{
  "error": "Idempotency key already used for a different request body."
}
```

## Design Decisions

- **In-memory store:** A `ConcurrentHashMap` is used to keep the implementation simple and fast for local and demo deployments.
- **Replay safety:** A per-key `CompletableFuture` holds the in-flight or completed outcome, which prevents duplicate processing and allows concurrent requests to wait for the same result.
- **Conflict detection:** Requests with the same key but a different payload are rejected immediately.
- **Processing simulation:** The service uses a 2-second delay to mimic a payment processor that takes time to finish a transaction.
- **TTL cleanup:** Completed records are expired after a retention window to avoid leaking memory over time.

## Example requests

### Curl example

```bash
curl -X POST http://localhost:8080/process-payment \
  -H "Idempotency-Key: payment-001" \
  -H "Content-Type: application/json" \
  -d '{"amount":100,"currency":"RWF"}'
```

### Duplicate replay test

```bash
curl -X POST http://localhost:8080/process-payment \
  -H "Idempotency-Key: payment-001" \
  -H "Content-Type: application/json" \
  -d '{"amount":100,"currency":"RWF"}'
```

## Notes

- The current implementation is intentionally lightweight and uses only the Java standard library plus Spring Boot.
- For production use, replacing the in-memory store with Redis or a database-backed store is recommended for durability and multi-instance deployments.
