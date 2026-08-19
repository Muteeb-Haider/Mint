# Architecture Decisions

Short-form ADRs for the choices in this codebase that weren't obvious or
had a real alternative. Each one names the alternative considered and why
it lost.

## Money is `BigDecimal`, never `double`/`float`

**Decision:** `Money` wraps `BigDecimal`, scaled to the currency's ISO 4217
minor unit, rounded `HALF_EVEN` by default.

**Why:** binary floating point can't exactly represent most decimal
fractions (`0.1 + 0.2 != 0.3` in IEEE 754 double precision). In a system
that sums many small amounts across many transactions, that imprecision
compounds into real discrepancies — exactly the class of bug a ledger
system exists to prevent. `HALF_EVEN` ("banker's rounding") was chosen
over `HALF_UP` because it doesn't statistically bias a long run of sums
upward or downward, which matters for a ledger that must sum to exactly
zero.

## Ledger entries are signed amounts, not debit/credit columns

**Decision:** `LedgerEntry.amount` is a signed `Money` — positive
increases the account's balance, negative decreases it — rather than
separate `debit`/`credit` columns with per-account-type sign conventions.

**Alternative considered:** traditional double-entry bookkeeping columns,
where whether a debit increases or decreases a balance depends on the
account's normal balance type (asset vs. liability vs. equity).

**Why the simpler form:** MINT's accounts are all functionally the same
kind for balance purposes (customer accounts and system clearing/revenue
accounts alike just hold a balance in one currency) — there's no asset/
liability distinction whose sign convention needs preserving. Signed
amounts make the core invariant ("entries belonging to one transaction sum
to zero, per currency") a literal sum instead of a sign-aware calculation,
which is both simpler to implement correctly and simpler to verify in a
test. See `LedgerTransaction`.

## Optimistic locking for account balances

**Decision:** `Account.version` + compare-and-swap updates (`UPDATE ...
WHERE version = ?`), with bounded retry on conflict.

**Alternative considered:** pessimistic locking (`SELECT ... FOR UPDATE`)
held across the transfer pipeline.

**Why:** see `ARCHITECTURE.md#concurrency-optimistic-locking` for the full
reasoning — in short, the transfer pipeline does variable-length work
(risk scoring, FX lookup) between reading an account and writing to it;
holding a row lock across all of that would serialize unrelated transfers
against a popular account far longer than the actual write takes.
Optimistic locking's cost is a retry under contention, not a blocked
connection.

## Materialized balance, verified by reconciliation

**Decision:** `Account.balance` is a stored, updated-in-lockstep value, not
recomputed from ledger entries on every read; `ReconciliationService`
independently recomputes it from the ledger and reports drift.

**Why:** summing every historical entry on every balance check doesn't
scale, but trusting a materialized value with no verification is exactly
the kind of silent-drift risk a financial system can't accept. Splitting
the two — fast reads normally, periodic/on-demand independent
verification — gets both properties instead of trading one for the other.

## Cross-currency transfers clear through a system account, never net directly

**Decision:** a EUR→USD transfer posts four ledger entries across two
currency groups (EUR: debit sender, credit `SYSTEM_FX_CLEARING`; USD:
debit `SYSTEM_FX_CLEARING`, credit receiver) rather than two entries that
would net EUR against USD.

**Why:** "1 EUR + −1 USD = 0" isn't a meaningful statement about money —
they're different units. Every ledger transaction must balance **within**
each currency present; a clearing account is the standard way to represent
the fact that a currency conversion happened without pretending two
different currencies can be summed.

## Idempotency: atomic claim, not check-then-insert

**Decision:** `IdempotencyStore.claim` must be a single atomic operation
(`ConcurrentHashMap#compute` in-memory; `INSERT ... ON CONFLICT DO
NOTHING` / conditional `UPDATE` in Postgres).

**Why:** a "check if the key exists, then insert if not" built from two
separate calls reopens the exact race idempotency exists to close — two
concurrent requests could both observe "not present" and both proceed.
This is the whole reason `IdempotencyStore` is designed around one atomic
method rather than a `find` + `save` pair.

## Business failure vs. operational failure in the idempotency record

**Decision:** a transfer that's correctly rejected (insufficient funds, an
expired quote, a `BLOCK` risk decision) completes the idempotency key
successfully — the key's stored result is that `FAILED` transfer, and a
retry returns it unchanged. Only genuinely unexpected exceptions (a
missing account, an infrastructure error) mark the idempotency record
itself `FAILED`, making the key available for a fresh attempt.

**Why:** "insufficient funds" is a well-defined, correct outcome of the
request — retrying it wouldn't produce a different answer, and silently
re-attempting money movement on every retry of a request that was already
correctly rejected is exactly the kind of bug idempotency is supposed to
prevent. See `CreateTransferService`'s Javadoc and
`retryAfterAnOperationalFailureSucceedsAsAFreshAttempt` in the test suite
for the contrast.

## FX rates are synthetic and deterministic, not a real market feed

**Decision:** `DeterministicFxRateProvider` triangulates rates through a
fixed EUR-anchored table with a seeded pseudo-random drift and fixed
spread — see its Javadoc for the exact algorithm.

**Why:** MINT is a simulator, not a trading system. A real market data
feed would require licensing, introduce non-determinism into tests (a rate
that changes between when a test asserts and when it runs), and imply an
accuracy guarantee this project doesn't make. Determinism also lets tests
assert exact quoted amounts rather than ranges.

## The risk engine is deterministic rules, not a model

**Decision:** fixed-weight rule scoring (`RiskEngine`), explicitly
documented as not a fraud-detection model.

**Why:** the point of this component is to demonstrate an **explainable
decision pipeline** — every point of a risk score traces to a named,
human-readable factor. That property matters regardless of whether the
underlying scorer is a rule set or a trained model, and rules are honest
about what MINT actually has (no historical fraud data to calibrate
against, no claim to catch real fraud).

## Minimal API-key authentication, not a full identity system

**Decision:** `ApiKeyAuthFilter` checks a single shared `X-API-Key` header
against an environment-configured value for `/api/v1/**`.

**Why:** building a real identity provider (per-user principals, OAuth,
token expiry) is a large, separate project and out of scope for what this
vertical slice demonstrates. A shared API key is honest about being a
minimal control — see `SECURITY.md` — while still satisfying "secrets via
environment variables, not hardcoded" and giving the API something better
than being wide open.

## What's deliberately deferred

Kafka + the transactional outbox pattern, Redis, chaos/failure simulation,
the React frontend, k6 load tests, and OpenTelemetry/Grafana are not built
in this vertical slice. Each is a substantial, separable piece of work;
see `docs/ROADMAP.md` for what each would add and why it wasn't necessary
to prove out the ledger/idempotency/concurrency/FX/fee/risk core first.
