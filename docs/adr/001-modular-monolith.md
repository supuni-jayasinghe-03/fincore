# ADR-001: Modular Monolith Architecture

## Context
We need to choose an architecture for a payment processing platform. Options considered:
- Microservices
- Modular monolith
- Traditional layered monolith

## Decision
**Modular monolith** — domain modules within a single deployable unit, with clear boundaries enforced by package structure.

## Rationale
- **Single-person team** — microservices add operational complexity (service discovery, distributed tracing, network failures) without the team size to justify it
- **Transactional consistency** — payments require ACID guarantees across wallet debits and ledger entries. In microservices, this requires sagas or 2PC everywhere; in a monolith, a single `@Transactional` does the job
- **Extractable** — module boundaries are designed so any module can become a service later. Package-private classes enforce encapsulation now; network boundaries can replace them later
- **Performance** — in-process method calls are nanoseconds; network calls are milliseconds. For a payment platform where latency matters, fewer network hops is better

## Consequences
- Must maintain discipline on module boundaries (no cross-module entity references)
- All modules share one database — schema ownership is by convention, not enforcement
- Scaling is all-or-nothing (vertical) unless we extract a module later