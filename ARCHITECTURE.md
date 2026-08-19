# Architecture

## Layering

MINT's backend follows a hexagonal (ports & adapters) layout. Dependencies
point inward only: infrastructure depends on application, application
depends on domain, and domain depends on nothing outside the JDK.

```mermaid
flowchart TB
    subgraph Infrastructure
        WEB[web<br/>REST controllers, DTOs]
        JPA[persistence.jpa / persistence.adapter<br/>Postgres via Spring Data JPA]
        MEM[adapter.inmemory<br/>in-memory port implementations]
        CFG[config<br/>Spring wiring, main class]
    end

    subgraph Application
        SVC[service<br/>CreateTransferService, TransferReviewService,
        ReconciliationService, AccountFundingService]
        PORT[port<br/>AccountRepository, LedgerRepository,
        TransferRepository, FxQuoteRepository,
        RiskDecisionRepository, AuditEventRepository,
        IdempotencyStore]
    end

    subgraph Domain
        MONEY[money<br/>Money, Currency]
        LEDGER[ledger<br/>LedgerEntry, LedgerTransaction, Ledger]
        ACCOUNT[account<br/>Account, AccountType]
        TRANSFER[transfer<br/>Transfer, TransferStateMachine]
        FX[fx<br/>FXRate, FXQuote, DeterministicFxRateProvider]
        FEE[fee<br/>FeeEngine, FeeRule]
        RISK[risk<br/>RiskEngine, RiskDecision]
        IDEM[idempotency<br/>IdempotencyRecord]
        RECON[reconciliation<br/>ReconciliationReport]
    end

    WEB --> SVC
    CFG --> SVC
    JPA -.implements.-> PORT
    MEM -.implements.-> PORT
    SVC --> PORT
    SVC --> MONEY & LEDGER & ACCOUNT & TRANSFER & FX & FEE & RISK & IDEM & RECON
```

Domain code (`com.mint.domain.*`) has zero Spring, JPA, or Kafka imports —
every class there is plain Java, constructible and testable with `new`.
Application services (`com.mint.application.service.*`) are also plain
Java classes; they depend only on the **ports** they need
(`com.mint.application.port.*`), never on a concrete adapter. Two adapter
families implement those ports today:

- `infrastructure.persistence.jpa` / `.adapter` — the real, Postgres-backed
  implementation used in production.
- `infrastructure.adapter.inmemory` — a fast, dependency-free
  implementation used by the test suite (see "Testing strategy" below) and
  suitable as a local demo mode without a database.

Swapping one for the other is exactly what a `@Configuration` class does
(`ServiceConfiguration` wires the JPA adapters into the Spring context);
the application layer never has to know which one is active.

## The ledger and balances

Every completed transfer produces a `LedgerTransaction`: a set of
`LedgerEntry` rows that must sum to zero **within each currency present**.
A same-currency transfer needs two entries (debit sender, credit
receiver); a cross-currency transfer needs four, because the two
currencies can never be netted against each other directly — a system
`SYSTEM_FX_CLEARING` account absorbs both legs (see `AccountType`'s
Javadoc). Fees add a third or fifth entry crediting a `SYSTEM_FEE_REVENUE`
account, still balanced within the same currency group.

`LedgerTransaction.of` (and its private `build`) is the **only** way to
construct one, and it validates the balance invariant before the object
can exist — there is no code path that can persist an unbalanced
transaction, because there is no way to construct one in the first place.

### Materialized balance vs. derived balance

`Account.balance()` is a materialized value, updated in lockstep with the
ledger (same call, same transactional boundary — see `LedgerPoster`), not
computed by summing entries on every read. Two reasons:

1. **Performance.** An account with years of transaction history would
   otherwise need to sum thousands of rows on every balance check.
2. **It's still checkable.** `ReconciliationService` independently
   recomputes each account's balance by summing its ledger entries and
   compares it to the materialized value, flagging any drift. Correctness
   doesn't rely on the materialized balance being trusted blindly — it's
   verified against the source of truth on a schedule (or on demand via
   `POST /api/v1/reconciliation/runs`).

## Concurrency: optimistic locking

`Account` carries a `version`. Every write path (`AccountRepository#save`)
is a compare-and-swap: `UPDATE accounts SET ... WHERE id = ? AND version =
?`, and zero rows affected means someone else updated the account first —
the caller (`AccountEntryApplier`) re-reads the current row and retries,
bounded at 5 attempts.

**Why optimistic instead of pessimistic (`SELECT ... FOR UPDATE`) locking:**

- A transfer's pipeline (validate → risk-score → post ledger entries) does
  variable-length work between "decide to touch this account" and
  "actually touch it." Holding a row lock across that whole pipeline would
  serialize unrelated transfers against the same popular account (a
  merchant receiving many small payments, for instance) for far longer
  than the actual write takes.
- Lost updates and double-spending are exactly what the version check
  prevents: two concurrent writers can't both successfully update the same
  version, full stop, regardless of how they interleave.
- The failure mode under contention is a retry, not a blocked thread
  holding a database connection — better for throughput under the kind of
  bursty, uneven access pattern a transfer ledger actually sees.

The tradeoff: under very high contention on one account, optimistic
locking means retries (wasted work re-doing a computation) instead of
threads queueing. `TransferConcurrencyTest` (fast, in-memory) and
`JpaPersistenceIntegrationTest` (real Postgres) both prove this holds:
concurrent transfers that would together overdraw an account leave exactly
one completed and the balance mathematically correct, never negative,
never lost.

## Transfer lifecycle

```mermaid
stateDiagram-v2
    [*] --> CREATED
    CREATED --> VALIDATING
    CREATED --> FAILED
    VALIDATING --> RISK_CHECK
    VALIDATING --> FAILED
    RISK_CHECK --> PROCESSING: ALLOW
    RISK_CHECK --> REQUIRES_REVIEW: REVIEW
    RISK_CHECK --> FAILED: BLOCK
    REQUIRES_REVIEW --> PROCESSING: approved
    REQUIRES_REVIEW --> FAILED: rejected
    PROCESSING --> COMPLETED
    PROCESSING --> FAILED
    COMPLETED --> REVERSED
    FAILED --> REVERSED
    REVERSED --> [*]
```

`TransferStateMachine` is the single source of truth for which transitions
are legal; `Transfer.transitionTo` calls it on every state change, so an
illegal jump (e.g. `CREATED` straight to `COMPLETED`) throws rather than
silently succeeding.

## Idempotency

Every transfer request carries an `Idempotency-Key`. `IdempotencyStore`
requires implementations to make claiming a key **atomic**:
`InMemoryIdempotencyStore` relies on `ConcurrentHashMap#compute`;
`JpaIdempotencyStoreAdapter` relies on a Postgres unique constraint plus
`INSERT ... ON CONFLICT DO NOTHING` (falling back to a conditional
`UPDATE` to reclaim an expired-or-failed key). See `CreateTransferService`
for the business-failure-vs-operational-failure distinction that decides
whether a duplicate retry replays the same result or gets to try again.

## FX

`DeterministicFxRateProvider` generates synthetic rates: a fixed
EUR-anchored table triangulates every pair's mid rate, a seeded,
reproducible pseudo-random drift moves it slightly over time, and a fixed
spread produces bid/ask. This is explicitly not real market data — see its
Javadoc for the full algorithm. `FXQuote` locks in a rate for a bounded
window (`Duration`); executing an expired quote throws rather than
silently repricing.

## Testing strategy

Three Gradle tasks, each with a different purpose:

- **`test`** — domain unit tests, application-layer tests against the
  in-memory adapters (including real multi-threaded concurrency tests),
  and `@WebMvcTest` web-layer tests against mocked services. No Docker, no
  network, runs in seconds.
- **`integrationTest`** — the same kind of scenarios (including the
  concurrency and idempotency tests) run against a real Postgres instance
  via Testcontainers, proving the JPA adapters and Flyway schema actually
  hold the same guarantees the in-memory ones do. Requires Docker.
- **`invariantTest`** — the money-conservation suite: many synthetic
  transfers through the pure domain `Ledger`, checking the ledger-wide
  total and the sum of every account's derived balance stay at exactly
  zero. See `LedgerInvariantTest`.

## What's out of scope for this slice

Kafka, the transactional outbox pattern, Redis, chaos/failure simulation,
the React frontend, k6 load tests, and OpenTelemetry/Grafana are not built
yet. See `docs/ROADMAP.md` for why, and what each would add on top of what
exists today.
