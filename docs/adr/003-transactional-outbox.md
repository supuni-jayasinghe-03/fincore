# ADR-003: Transactional Outbox Pattern

## Context
After processing a payment, we need to publish an event to Kafka. The dual-write problem: if we save to the database and then publish to Kafka, either operation can fail independently, leaving the system inconsistent.

Options considered:
- Direct Kafka publish after DB commit
- Change Data Capture (CDC) with Debezium
- Transactional outbox

## Decision
**Transactional outbox** — write the event to an `outbox_events` table in the same database transaction as the business operation. A separate poller reads unpublished events and publishes them to Kafka.

## Rationale
- **Atomicity** — the business operation and the event are saved in one transaction. Either both happen or neither does
- **No additional infrastructure** — CDC requires Debezium + Kafka Connect. The outbox needs only a table and a scheduled poller
- **Retry-safe** — if Kafka is down, events accumulate in the outbox and are published when it recovers. No data loss
- **Ordering** — the poller processes events per aggregate (grouped by aggregate ID), preserving the order of operations for each entity

## Consequences
- Slight delay between DB commit and Kafka publish (poller interval)
- Outbox table grows — need a cleanup job for processed events
- At-least-once delivery — consumers must be idempotent