# ADR-004: Pessimistic Locking for Balance Mutations

## Context
Concurrent requests can modify the same wallet balance simultaneously (two deposits, a deposit and a withdrawal, a transfer between wallets). We need to prevent lost updates.

Options considered:
- Optimistic locking (`@Version`)
- Pessimistic locking (`SELECT ... FOR UPDATE`)
- Application-level distributed lock (Redis)

## Decision
**Pessimistic locking** (`SELECT ... FOR UPDATE`) for all balance-mutating operations. Optimistic locking (`@Version`) is kept as an additional safety net.

## Rationale
- **High contention expected** — payment platforms have hot wallets (merchant wallets receiving many payments). Optimistic locking would cause frequent retry storms
- **Short critical sections** — the lock is held only during balance calculation and update, typically <10ms
- **Deadlock prevention** — transfers lock two wallets. We prevent deadlocks by always locking in UUID order (lexicographic comparison), so all concurrent transfers acquire locks in the same sequence
- **No external dependency** — unlike Redis-based locks, pessimistic locks are managed by PostgreSQL, which is already in our stack

## Consequences
- Serialized access to hot wallets under high concurrency (throughput ceiling)
- Must keep transactions short — a long-running transaction holding a lock blocks all other operations on that wallet
- `findByExternalIdForUpdate` is a dedicated repository method to make the locking intent explicit