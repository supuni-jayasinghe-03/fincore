# ADR-006: JWT with Refresh Token Rotation

## Context
We need stateless authentication for the API. Options considered:
- Session-based (server-side state)
- JWT with long-lived tokens
- JWT with refresh token rotation

## Decision
**JWT access tokens (15 min) with refresh token rotation and reuse detection.**

## Rationale
- **Stateless** — access tokens are verified without a database lookup. Scales horizontally without shared session storage
- **Short-lived access tokens** — 15-minute window limits damage from a stolen token
- **Refresh token rotation** — every refresh issues a new refresh token and revokes the old one. If an attacker steals a refresh token and the legitimate user refreshes first, the attacker's token is already revoked
- **Reuse detection** — if a revoked refresh token is used, ALL of that user's refresh tokens are revoked. This catches the case where the attacker refreshes before the legitimate user

## Consequences
- Revocation of access tokens requires waiting for expiry (15 min) — acceptable for this use case
- Refresh tokens stored in database — adds a DB lookup per refresh, but refreshes are infrequent
- Clock skew between servers can cause premature token expiry — mitigated by using UTC everywhere