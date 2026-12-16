# ADR-007: Circuit Breaker for Provider Resilience

## Context
The payment provider is an external dependency that can be slow or unavailable. Without protection, a failing provider can consume all thread pool connections, causing cascading failure across the entire application.

## Decision
**Resilience4j circuit breaker** with retry and exponential backoff.

Configuration:
- Sliding window: 10 calls
- Failure threshold: 50%
- Open state duration: 30 seconds
- Retry: 3 attempts, 2s initial, 2x multiplier

## Rationale
- **Fast failure** — when the circuit is OPEN, calls fail immediately instead of waiting for a timeout. This frees threads for other work
- **Self-healing** — after 30 seconds, the circuit moves to HALF-OPEN and allows a test call. If it succeeds, the circuit closes and normal operation resumes
- **Backpressure** — prevents the application from overwhelming a struggling provider with retries
- **Observable** — circuit state changes are logged and exposed via Actuator metrics

## Consequences
- Payments submitted during OPEN state fail immediately — the saga compensating action credits the wallet back
- Must distinguish between transient failures (timeout, 503) and permanent failures (400, 404) — only transient failures should trigger the circuit
- Retry with exponential backoff can delay payment processing by up to ~14 seconds (2s + 4s + 8s)