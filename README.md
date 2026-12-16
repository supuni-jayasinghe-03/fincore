# FinCore Platform

A production-grade payment processing platform built as a modular monolith with Java 21 and Spring Boot 4.x. Demonstrates fintech domain patterns — double-entry ledger, idempotent payments, event-driven architecture, and external provider integration with saga-based compensation.

## System Architecture

```mermaid
graph TB
    Client[API Client] --> Gateway[REST API Layer]
    
    subgraph FinCore Platform
        Gateway --> Auth[Security Module<br/>JWT + RBAC]
        Auth --> CS[Customer Service]
        Auth --> AS[Account Service]
        Auth --> WS[Wallet Service]
        Auth --> PS[Payment Service]
        Auth --> RS[Reconciliation Service]
        
        WS --> Ledger[(Double-Entry Ledger)]
        PS --> Outbox[Transactional Outbox]
        Outbox --> Poller[Outbox Poller]
        Poller --> Kafka[Apache Kafka]
        Kafka --> Consumer[Payment Event Consumer]
        
        PS --> Provider[Provider Client<br/>Circuit Breaker + Retry]
        RS --> Scheduler[Reconciliation Scheduler]
    end
    
    subgraph External
        Provider --> Simulator[Payment Provider<br/>Simulator - Python/FastAPI]
        Simulator --> Webhook[Webhook Callback]
        Webhook --> Gateway
    end
    
    subgraph Data
        CS --> DB[(PostgreSQL)]
        AS --> DB
        WS --> DB
        PS --> DB
        RS --> DB
    end
    
    subgraph Monitoring
        Gateway --> Actuator[Spring Actuator]
        Actuator --> Prometheus[Prometheus Metrics]
        Actuator --> Health[Health Checks]
    end
```

## Tech Stack

| Layer | Technology                                |
|-------|-------------------------------------------|
| Language | Java 21                                   |
| Framework | Spring Boot 4.x                           |
| Database | PostgreSQL 16                             |
| Migrations | Flyway                                    |
| Messaging | Apache Kafka (KRaft mode)                 |
| Auth | JWT (HMAC-SHA256) + Spring Security       |
| Resilience | Resilience4j (Circuit Breaker + Retry)    |
| Monitoring | Spring Actuator + Micrometer + Prometheus |
| Logging | Logback + Logstash (structured JSON)      |
| Rate Limiting | Bucket4j (token bucket)                   |
| API Docs | SpringDoc OpenAPI / Swagger UI            |
| Containerization | Docker (multi-stage build)                |
| Payment Simulator | Python 3.13 / FastAPI                     |

## Domain Modules

### Customer & Account Management
- Customer lifecycle (KYC states: PENDING → ACTIVE → SUSPENDED → CLOSED)
- Multi-account support per customer (SAVINGS, CHECKING, BUSINESS)
- Status transition validation with state machine enforcement

### Wallet & Double-Entry Ledger
- Append-only ledger — no updates, no deletes
- `BigDecimal` for all monetary calculations (never `double`)
- Pessimistic locking (`SELECT ... FOR UPDATE`) for balance mutations
- Optimistic locking (`@Version`) for concurrent access detection
- Consistent lock ordering (UUID comparison) to prevent deadlocks in transfers

### Payment Processing
- Idempotency keys for payment deduplication
- Transactional outbox pattern for reliable event publishing
- Per-aggregate ordering in outbox poller to prevent out-of-order delivery
- Saga pattern with compensating actions for multi-step payment flows

### External Provider Integration
- WebClient (non-blocking) for provider communication
- Circuit breaker: CLOSED → OPEN (50% failure) → HALF-OPEN (30s)
- Retry with exponential backoff (3 attempts, 2s base, 2x multiplier)
- HMAC-SHA256 webhook signature verification
- Payment Provider Simulator (Python/FastAPI) with configurable success/failure/async outcomes

### Reconciliation Engine
- Automated balance verification (wallet balance vs ledger sum)
- Status categories: MATCHED, MISMATCHED, MISSING_ENTRIES, UNEXPECTED_ENTRIES
- Scheduled daily reconciliation runs

### Security
- JWT authentication with refresh token rotation
- Refresh token reuse detection (revoke all on reuse)
- Brute force protection — account lock after 5 failed attempts, auto-unlock after 15 minutes
- Role-based access control (ADMIN, USER, VIEWER)
- BCrypt password hashing (strength 12)

### Production Readiness
- Custom health indicators (Kafka, Payment Provider)
- Business metrics (payments created/completed/failed, webhook counts, provider call duration)
- Structured JSON logging with MDC request tracing
- Per-IP rate limiting (100 req/min, token bucket algorithm)
- Environment profiles (dev/prod) with HikariCP connection pool tuning
- Docker multi-stage build (JDK → JRE, non-root user, G1GC)

## Architecture Decisions

Key decisions are documented as ADRs in [`docs/adr/`](docs/adr/):

| ADR | Decision |
|-----|----------|
| [001](docs/adr/001-modular-monolith.md) | Modular monolith over microservices |
| [002](docs/adr/002-double-entry-ledger.md) | Append-only double-entry ledger |
| [003](docs/adr/003-transactional-outbox.md) | Transactional outbox over direct Kafka publish |
| [004](docs/adr/004-pessimistic-locking.md) | Pessimistic locking for balance mutations |
| [005](docs/adr/005-saga-pattern.md) | Saga pattern for external provider integration |
| [006](docs/adr/006-jwt-authentication.md) | JWT with refresh token rotation |
| [007](docs/adr/007-circuit-breaker.md) | Circuit breaker for provider resilience |
| [008](docs/adr/008-kafka-kraft.md) | Kafka KRaft mode (no ZooKeeper) |

## Project Structure

```
fincore-platform/
├── src/main/java/com/fincore/fincore_platform/
│   ├── common/
│   │   ├── dto/                  # ApiResponse, shared DTOs
│   │   ├── exception/            # Global exception handler
│   │   ├── filter/               # Rate limiting, request logging
│   │   ├── health/               # Custom health indicators
│   │   └── metrics/              # Business metrics
│   ├── customer/
│   │   ├── controller/
│   │   ├── dto/
│   │   ├── entity/
│   │   ├── repository/
│   │   └── service/
│   ├── account/                  # Same structure as customer
│   ├── wallet/                   # Wallet + Ledger
│   ├── payment/                  # Payment + Outbox
│   ├── reconciliation/           # Reconciliation engine
│   ├── security/                 # JWT + Auth
│   ├── kafka/                    # Producer, consumer, config
│   └── provider/                 # External provider client
├── src/main/resources/
│   ├── application.yml
│   ├── application-dev.yml
│   ├── application-prod.yml
│   ├── db/migration/             # Flyway migrations V1-V11
│   └── logback-spring.xml
├── docs/
│   └── adr/                      # Architecture Decision Records
├── docker-compose.yml
├── Dockerfile
└── pom.xml
```

## Getting Started

### Prerequisites
- Java 21
- Docker & Docker Compose
- Gradle 9.9.2+

### Run with Docker Compose

```bash
# Start all services
docker-compose up --build -d

# Verify health
curl http://localhost:8080/actuator/health | jq

# View API docs
open http://localhost:8080/swagger-ui.html

# View Prometheus metrics
curl http://localhost:8080/actuator/prometheus
```

### Run Locally (Development)

```bash
# Start dependencies
docker-compose up postgres kafka -d

# Start payment simulator
cd ../payment-provider-simulator
docker-compose up -d

# Run the application
./gradlew bootRun --args='--spring.profiles.active=dev'

# Run tests
./gradlew test
```

### Environment Variables

| Variable | Default | Description |
|----------|---------|-------------|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/fincore` | Database URL |
| `SPRING_DATASOURCE_USERNAME` | `fincore` | Database user |
| `SPRING_DATASOURCE_PASSWORD` | `fincore123` | Database password |
| `SPRING_KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | Kafka brokers |
| `APP_PROVIDER_BASE_URL` | `http://localhost:9090` | Payment provider URL |
| `JWT_SECRET` | (dev default) | JWT signing key (base64) |

## API Endpoints

### Authentication
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/v1/auth/register` | Register new user |
| POST | `/api/v1/auth/login` | Login and get tokens |
| POST | `/api/v1/auth/refresh` | Refresh access token |

### Customers
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/v1/customers` | Create customer |
| GET | `/api/v1/customers` | List customers (paginated) |
| GET | `/api/v1/customers/{id}` | Get customer by ID |
| PATCH | `/api/v1/customers/{id}/status` | Update customer status |

### Accounts
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/v1/accounts` | Create account |
| GET | `/api/v1/accounts` | List accounts (paginated) |
| GET | `/api/v1/accounts/{id}` | Get account by ID |
| PATCH | `/api/v1/accounts/{id}/status` | Update account status |

### Wallets
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/v1/wallets` | Create wallet |
| GET | `/api/v1/wallets/{id}` | Get wallet by ID |
| POST | `/api/v1/wallets/{id}/deposit` | Deposit funds |
| POST | `/api/v1/wallets/{id}/withdraw` | Withdraw funds |
| POST | `/api/v1/wallets/transfer` | Transfer between wallets |
| GET | `/api/v1/wallets/{id}/ledger` | Get ledger entries |

### Payments
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/v1/payments` | Create payment |
| GET | `/api/v1/payments/{id}` | Get payment by ID |

### Reconciliation
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/v1/reconciliation/trigger` | Trigger reconciliation |
| GET | `/api/v1/reconciliation/runs` | List reconciliation runs |
| GET | `/api/v1/reconciliation/runs/{id}` | Get run with results |

### Monitoring
| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/actuator/health` | Health check |
| GET | `/actuator/prometheus` | Prometheus metrics |
| GET | `/actuator/info` | Application info |

## Sequence Diagrams

### Payment Processing Flow

```mermaid
sequenceDiagram
    participant C as Client
    participant PS as PaymentService
    participant W as WalletService
    participant DB as PostgreSQL
    participant OB as Outbox
    participant K as Kafka
    participant PP as Payment Provider

    C->>PS: POST /payments (idempotency key)
    PS->>DB: Check idempotency key
    alt Duplicate
        DB-->>PS: Existing payment
        PS-->>C: 200 OK (existing)
    else New Payment
        PS->>W: Debit source wallet
        W->>DB: SELECT ... FOR UPDATE
        W->>DB: Update balance + ledger entry
        PS->>DB: Save payment (PENDING)
        PS->>OB: Save outbox event
        PS-->>C: 201 Created
        
        Note over OB,K: Outbox Poller (async)
        OB->>K: Publish event
        OB->>DB: Mark PROCESSED
        
        Note over PS,PP: Provider Integration
        PS->>PP: Submit payment
        PP-->>PS: PENDING/SUCCESS/FAILURE
        
        alt Webhook Callback
            PP->>PS: Webhook (HMAC signed)
            PS->>DB: Update payment status
            alt Failed
                PS->>W: Compensate (credit back)
            end
        end
    end
```

### Authentication Flow

```mermaid
sequenceDiagram
    participant C as Client
    participant AC as AuthController
    participant AS as AuthService
    participant JWT as JwtService
    participant DB as PostgreSQL

    C->>AC: POST /auth/login
    AS->>DB: Find user by email
    AS->>AS: Verify BCrypt password
    
    alt Failed (5 attempts)
        AS->>DB: Increment failed count
        AS-->>C: 423 Account Locked
    else Success
        AS->>DB: Reset failed count
        AS->>JWT: Generate access token (15min)
        AS->>JWT: Generate refresh token (7d)
        AS->>DB: Save refresh token
        AS-->>C: 200 OK (tokens)
    end

    Note over C,DB: Later - Token Refresh
    C->>AC: POST /auth/refresh
    AS->>DB: Find refresh token
    
    alt Reuse Detected
        AS->>DB: Revoke ALL user tokens
        AS-->>C: 401 Unauthorized
    else Valid
        AS->>DB: Revoke old token
        AS->>JWT: Generate new token pair
        AS->>DB: Save new refresh token
        AS-->>C: 200 OK (new tokens)
    end
```

### Reconciliation Flow

```mermaid
sequenceDiagram
    participant S as Scheduler
    participant RS as ReconciliationService
    participant WR as WalletRepository
    participant LR as LedgerRepository
    participant DB as PostgreSQL

    S->>RS: Trigger daily reconciliation
    RS->>DB: Create ReconciliationRun (RUNNING)
    RS->>WR: Get all active wallets
    
    loop Each Wallet
        RS->>WR: Get wallet balance
        RS->>LR: SUM(credits) - SUM(debits)
        
        alt Balance matches ledger
            RS->>DB: Save result (MATCHED)
        else Balance mismatch
            RS->>DB: Save result (MISMATCHED)
        end
    end
    
    RS->>DB: Update run (COMPLETED)
```

## License

This project is a portfolio demonstration. Not intended for production financial use.