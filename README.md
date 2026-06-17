# Wallet Ledger Service

A production-grade, double-entry wallet ledger service built with Spring Boot 3, backed by an H2 in-memory database, and documented with Swagger/OpenAPI — designed around a derived (never-stored) balance and database-enforced idempotency.

![Java](https://img.shields.io/badge/Java-17-orange) ![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.5-brightgreen) ![H2](https://img.shields.io/badge/Database-H2-blue) ![Swagger](https://img.shields.io/badge/Docs-Swagger-85EA2D) ![Tests](https://img.shields.io/badge/Tests-JUnit%205-25A162) ![License](https://img.shields.io/badge/License-Unspecified-lightgrey)

## Table of Contents

- Quick Start
- Domain Model
- Environment Variables
- API Reference
- curl Examples
- Postman
- Swagger UI & H2 Console
- Architecture & Design Decisions
- Testing Strategy
- Tech Stack

## Quick Start

### Prerequisites

- Java 17+
- Maven 3.8+

**1. Clone the repository**

```bash
git clone <repository-url>
cd WalletLedgerService
```

**2. Build and run**

No external database setup is required — H2 runs entirely in-memory and initializes automatically on startup.

```bash
mvn clean package -DskipTests
java -jar target/walletledger-1.0.0.jar
```

Or with the Maven plugin directly:

```bash
mvn spring-boot:run
```

**3. Verify**

```bash
curl -s -X POST http://localhost:8080/wallets \
  -H "Content-Type: application/json" \
  -d '{"ownerId":"alice","currency":"NGN"}' | jq .
```

---

## Domain Model

### Wallet

| Field | Type | Notes |
|---|---|---|
| id | UUID (PK) | Auto-generated |
| ownerId | String | Not blank |
| currency | Currency enum | NGN, USD, GBP |
| createdAt | LocalDateTime | Set on persist |
| **balance** | *computed* | Never stored — always derived from ledger |

### Transaction

| Field | Type | Notes |
|---|---|---|
| id | UUID (PK) | Auto-generated |
| idempotencyKey | String (unique) | DB unique constraint |
| type | TransactionType enum | CREDIT or DEBIT |
| walletId | UUID | FK to Wallet |
| amount | BigDecimal | Positive, max 2 decimal places |
| currency | Currency enum | Must match wallet currency |
| status | TransactionStatus | PENDING → COMPLETED or FAILED |
| failureReason | String (nullable) | Set when status = FAILED |
| createdAt | LocalDateTime | Set on persist |
| completedAt | LocalDateTime (null) | Set when COMPLETED |

### LedgerEntry (insert-only, never updated or deleted)

| Field | Type | Notes |
|---|---|---|
| id | UUID (PK) | Auto-generated |
| transactionId | UUID | FK to Transaction |
| walletId | UUID | FK to Wallet |
| type | TransactionType | CREDIT or DEBIT |
| amount | BigDecimal | Transaction amount |
| runningBalance | BigDecimal | Wallet balance after this entry |
| createdAt | LocalDateTime | Set on persist |

---

## Environment Variables

| Variable | Default | Description |
|---|---|---|
| `server.port` | `8080` | HTTP port |
| H2 JDBC URL | `jdbc:h2:mem:walletdb;DB_CLOSE_DELAY=-1` | In-memory connection string, set automatically |
| H2 console username | `sa` | Console login only |
| H2 console password | *(empty)* | Console login only |

Unlike a Postgres-backed service, no `DB_USERNAME` / `DB_PASSWORD` configuration is needed — H2 is in-memory and self-initializing.

---

## API Reference

Responses return the resource DTO directly (create/get endpoints return a `WalletResponse`, `TransactionResponse`, etc.) — there is no `success`/`data` envelope wrapper. Errors are returned as an `ErrorResponse` via `GlobalExceptionHandler`.

### Endpoints

| Method | Path | Description |
|---|---|---|
| POST | `/wallets` | Create a wallet |
| GET | `/wallets/{id}` | Get wallet with computed balance |
| GET | `/wallets/{id}/statement` | Get wallet ledger entries (chronological) |
| POST | `/transactions` | Submit a CREDIT or DEBIT transaction |
| GET | `/transactions/{id}` | Get transaction details |
| POST | `/transfers` | Atomic inter-wallet transfer |

### Response Shapes

**POST /wallets**

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "ownerId": "alice",
  "currency": "NGN",
  "createdAt": "2026-06-17T10:30:00",
  "balance": 0.00
}
```

**GET /wallets/{id}**

```json
{
  "id": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "ownerId": "alice",
  "currency": "NGN",
  "createdAt": "2026-06-17T10:30:00",
  "balance": 500.00
}
```

**GET /wallets/{id}/statement**

```json
[
  {
    "id": "a1b2c3d4-7890-4abc-9def-1234567890ab",
    "transactionId": "b2c3d4e5-8901-4bcd-aef0-234567890abc",
    "walletId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
    "type": "CREDIT",
    "amount": 500.00,
    "runningBalance": 500.00,
    "createdAt": "2026-06-17T10:31:00"
  }
]
```

**POST /transactions**

```json
{
  "id": "b2c3d4e5-8901-4bcd-aef0-234567890abc",
  "idempotencyKey": "tx-001",
  "type": "CREDIT",
  "walletId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "amount": 500.00,
  "currency": "NGN",
  "status": "COMPLETED",
  "failureReason": null,
  "createdAt": "2026-06-17T10:31:00",
  "completedAt": "2026-06-17T10:31:00"
}
```

**GET /transactions/{id}**

Same shape as the `POST /transactions` response above.

**POST /transfers**

*The original docs didn't specify exact `TransferRequest`/`TransferResponse` field names — the shape below is inferred from the atomic-transfer business rule (single source, single destination, single amount) and should be confirmed against `TransferRequest.java` / `TransferResponse.java`.*

```json
{
  "sourceWalletId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "destinationWalletId": "9c858901-8a57-4791-81fe-4c455b099bc9",
  "amount": 100.00,
  "idempotencyKey": "transfer-001"
}
```

---

## curl Examples

```bash
# Create a wallet
curl -s -X POST http://localhost:8080/wallets \
  -H "Content-Type: application/json" \
  -d '{"ownerId":"alice","currency":"NGN"}' | jq .

# Get wallet (with computed balance)
curl -s http://localhost:8080/wallets/<walletId> | jq .

# Get wallet statement
curl -s http://localhost:8080/wallets/<walletId>/statement | jq .

# Submit a CREDIT transaction
curl -s -X POST http://localhost:8080/transactions \
  -H "Content-Type: application/json" \
  -d '{"idempotencyKey":"tx-001","type":"CREDIT","walletId":"<walletId>","amount":500.00,"currency":"NGN"}' | jq .

# Submit a DEBIT transaction
curl -s -X POST http://localhost:8080/transactions \
  -H "Content-Type: application/json" \
  -d '{"idempotencyKey":"tx-002","type":"DEBIT","walletId":"<walletId>","amount":200.00,"currency":"NGN"}' | jq .

# Get a transaction by id
curl -s http://localhost:8080/transactions/<transactionId> | jq .

# Atomic transfer between wallets
curl -s -X POST http://localhost:8080/transfers \
  -H "Content-Type: application/json" \
  -d '{"sourceWalletId":"<walletId1>","destinationWalletId":"<walletId2>","amount":100.00,"idempotencyKey":"transfer-001"}' | jq .
```

---

## Postman

**Option A — Auto-import from OpenAPI spec (recommended)**

1. Open Postman → Import → Link
2. Paste: `http://localhost:8080/api-docs`
3. Postman generates the complete collection with all endpoints, parameters, and example responses.

**Option B — Manual collection**

1. Create a new collection: `Wallet Ledger`
2. Add a collection variable: `baseUrl = http://localhost:8080`
3. Add a request for each endpoint: `{{baseUrl}}/wallets`, `{{baseUrl}}/transactions`, `{{baseUrl}}/transfers`, etc.
4. Run the collection in sequence (create wallet → credit → debit → statement → transfer) to verify all endpoints respond correctly.

---

## Swagger UI & H2 Console

| URL | Description |
|---|---|
| `http://localhost:8080/swagger-ui.html` | Interactive Swagger UI — try requests directly in the browser |
| `http://localhost:8080/api-docs` | Raw OpenAPI JSON spec (for Postman import) |
| `http://localhost:8080/h2-console` | H2 web console — JDBC URL `jdbc:h2:mem:walletdb;DB_CLOSE_DELAY=-1`, user `sa`, empty password |

---

## Architecture & Design Decisions

### Project structure

```
src/
└── main/
│   ├── java/com/digicore/walletledger/
│   │   ├── WalletLedgerApplication.java
│   │   ├── config/SwaggerConfig.java
│   │   ├── controller/
│   │   │   ├── WalletController.java
│   │   │   ├── TransactionController.java
│   │   │   └── TransferController.java
│   │   ├── domain/
│   │   │   ├── Wallet.java
│   │   │   ├── Transaction.java
│   │   │   └── LedgerEntry.java
│   │   ├── dto/
│   │   │   ├── request/   # CreateWalletRequest, CreateTransactionRequest, TransferRequest
│   │   │   └── response/  # WalletResponse, TransactionResponse, LedgerEntryResponse, TransferResponse, ErrorResponse
│   │   ├── enums/          # Currency, TransactionType, TransactionStatus
│   │   ├── exception/      # CurrencyMismatchException, DuplicateTransactionException,
│   │   │                   # InsufficientFundsException, TransactionNotFoundException,
│   │   │                   # WalletNotFoundException, handler/GlobalExceptionHandler
│   │   ├── mapper/         # WalletMapper, TransactionMapper, LedgerEntryMapper
│   │   ├── repository/     # WalletRepository, TransactionRepository, LedgerEntryRepository
│   │   └── service/
│   │       ├── WalletService.java / TransactionService.java / LedgerEntryService.java / TransferService.java
│   │       └── impl/       # corresponding *Impl classes
│   └── resources/application.properties
└── test/java/com/digicore/walletledger/
    ├── WalletServiceTest.java
    ├── TransactionServiceTest.java
    ├── LedgerEntryServiceTest.java
    └── TransferServiceTest.java
```

### Key design decisions

**Balance is derived, never stored.** Wallet balance is computed as `SUM(CREDIT) − SUM(DEBIT)` over the ledger rather than persisted on the Wallet entity. This removes any risk of drift between a cached balance and the underlying transaction history — the balance is always provably correct because it's a query, not a field that can go stale.

**Idempotency is enforced at the database level.** Every transaction request carries an `idempotencyKey` backed by a DB `UNIQUE` constraint. Submitting the same key twice returns the original transaction with no new side effects. Doing this at the database layer — rather than an application-level check-then-insert — makes the guarantee hold even under concurrent requests: if two threads race on the same key, the second insert is rejected outright, and the resulting `DataIntegrityViolationException` is caught and resolved by fetching the existing record.

**Two-phase transaction lifecycle.** Transactions start `PENDING` and resolve to either `COMPLETED` (ledger entry written, `completedAt` set) or `FAILED` (`failureReason` populated, no ledger entry). Modeling intent and outcome as separate states leaves room for future asynchronous processing without a schema change.

**DEBIT validation prevents overdraft.** If the wallet balance is less than the requested debit amount, the transaction is saved as `FAILED` with an explanatory `failureReason` instead of throwing or partially applying the debit. No ledger entry is created, so the ledger can never reflect a negative balance.

**Currency mismatch is a failure, not an error.** A transaction whose currency doesn't match its wallet's currency is recorded as `FAILED` with a `failureReason` rather than rejected outright, preserving a full audit trail of attempted transactions, successful or not.

**LedgerEntry is insert-only.** The `LedgerEntry` entity is annotated `@Immutable` (Hibernate) and is never updated or deleted after creation. Because the ledger is append-only, both the derived balance and the statement endpoint are always reconstructable from a complete, tamper-evident history.

**Transfers are atomic.** `POST /transfers` debits the source wallet and credits the destination wallet inside a single `@Transactional` method, so a failure on either leg rolls back the entire operation rather than leaving one wallet debited without a matching credit.

**BigDecimal for all monetary values.** `double` and `float` are binary floating-point types that can't represent most decimal fractions exactly — unacceptable for money. `BigDecimal`, validated with `@Positive` and `@Digits(integer=17, fraction=2)`, guarantees exact decimal arithmetic with at most two decimal places.

**UUID primary keys.** Using UUIDs instead of sequential integers keeps record counts and creation order from leaking when an id is exposed in a URL.

---

## Testing Strategy

| Test class | Coverage |
|---|---|
| `WalletServiceTest` | Create wallet, balance computation, not-found handling |
| `TransactionServiceTest` | CREDIT/DEBIT lifecycle, insufficient funds, currency mismatch, idempotency, amount validation |
| `LedgerEntryServiceTest` | Statement ordering, running balance correctness |
| `TransferServiceTest` | Successful atomic transfer, insufficient funds rollback |

### Run the tests

```bash
# All tests
mvn test

# Verbose — shows each test name as it runs
mvn test -Dsurefire.useFile=false

# Single class
mvn test -Dtest=TransactionServiceTest
```

Expected output:

```
[INFO] BUILD SUCCESS
```

---

## Tech Stack

| Layer | Technology |
|---|---|
| Runtime | Java 17 |
| Framework | Spring Boot 3.2.5 |
| Data | Spring Data JPA, Hibernate |
| Database | H2 (in-memory, runtime) |
| Validation | Bean Validation (spring-boot-starter-validation) |
| Documentation | springdoc-openapi-starter-webmvc-ui 2.5.0 (Swagger UI) |
| Boilerplate | Lombok (optional) |
| Testing | JUnit 5, Mockito |
| Build | Maven |# WalletLedgerService
