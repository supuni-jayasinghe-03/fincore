# ADR-005: Saga Pattern for Provider Integration

## Context
Processing a payment involves a local operation (debit wallet) and an external operation (submit to payment provider). If the provider call fails or times out after the wallet has been debited, we need to undo the debit.

Options considered:
- Two-phase commit (2PC)
- Saga with compensating actions
- Reserve/capture pattern

## Decision
**Saga pattern with compensating actions** — debit first, then submit to provider. If the provider fails, execute a compensating credit to reverse the debit.

## Rationale
- **No distributed transaction coordinator needed** — 2PC requires both participants to support the XA protocol. External payment providers don't
- **Explicit compensation** — each step has a defined undo operation. Debit → compensate with credit. The compensation is a real ledger entry, maintaining the audit trail
- **Timeout handling** — if the provider doesn't respond, we don't know if the payment succeeded. We mark it as PENDING and wait for the webhook. If no webhook arrives within the timeout window, reconciliation catches it

## Consequences
- Temporary inconsistency — between debit and provider confirmation, the wallet shows a lower balance
- Compensation entries appear in the ledger (visible in audit trail — this is a feature, not a bug)
- Requires idempotent provider calls — if we retry, the provider must not process the payment twice