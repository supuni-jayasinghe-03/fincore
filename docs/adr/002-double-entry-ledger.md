# ADR-002: Append-Only Double-Entry Ledger

## Context
We need to track financial movements in wallets. Options considered:
- Simple balance field with increment/decrement
- Single-entry transaction log
- Double-entry ledger

## Decision
**Append-only double-entry ledger** where every financial movement creates exactly two entries: a debit and a credit.

## Rationale
- **Auditability** — append-only means no history is ever lost. Regulators and auditors can trace every cent
- **Self-verifying** — sum of all debits must equal sum of all credits. If they don't, something is wrong and we know immediately
- **Reconcilable** — wallet balance can be independently verified by summing ledger entries. This is exactly what the reconciliation engine does
- **Industry standard** — every bank, payment processor, and financial institution uses double-entry bookkeeping. It's survived 700 years for good reason

## Consequences
- More storage (two rows per transaction instead of one)
- `LedgerEntry` has no `@UpdateTimestamp` — entries are immutable after creation
- Corrections are made by adding new compensating entries, never by editing existing ones
- `BigDecimal` is mandatory — `double` introduces floating-point errors in financial math