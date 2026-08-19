# Roadmap

MINT's first vertical slice proves out the core correctness engineering —
double-entry ledger, idempotency, optimistic-locked concurrency, FX
quoting, fees, an explainable risk engine, and reconciliation — with a
real REST API backed by Postgres. Everything below is genuinely not built
yet; this is a plan, not a claim.

## Phase 2 — Event-driven processing

- **Kafka domain events** (`TransferCreated`, `TransferValidated`,
  `RiskAssessmentCompleted`, `TransferProcessingStarted`,
  `TransferCompleted`, `TransferFailed`, `TransferReversed`,
  `LedgerEntryCreated`, `ReconciliationCompleted`), each carrying an event
  id, type, aggregate id, timestamp, and schema version.
- **Transactional outbox**: write the domain event to an `outbox` table in
  the same database transaction as the state change it describes, then a
  separate publisher relays outbox rows to Kafka and marks them sent. This
  is what closes the gap where a DB commit succeeds but the corresponding
  event is lost — see `CreateTransferService`'s current design, which
  already keeps ledger + account + transfer writes in one transaction;
  the outbox extends that guarantee to the event published from it.
  Consumers are idempotent: they upsert on event id, so a redelivered
  message doesn't double-apply its effect (mirrors the idempotency
  approach already used at the HTTP layer).
- **Partitioning**: partition by aggregate id (transfer id) so all events
  for one transfer are strictly ordered; document the resulting
  per-partition ordering guarantee and its limits across partitions.

## Phase 3 — Chaos / failure simulation

A development-only mechanism (behind a Spring profile, never enabled
outside local dev) to inject: Postgres unavailability, Kafka
unavailability, consumer delay, duplicate message delivery, message
delivery failure, added network latency, and partial transfer failure —
then demonstrate the system recovering: retries converge, reconciliation
catches injected inconsistencies, duplicate delivery doesn't duplicate
ledger entries.

## Phase 4 — Frontend

A React + TypeScript + Vite dashboard: accounts and balances, transfer
creation, FX quoting, transfer status and risk factors, transaction
history, reconciliation status, system health, and a dedicated Failure
Simulator page wired to Phase 3's chaos endpoints. Original visual
identity — no resemblance to any existing product's UI.

## Phase 5 — Load testing

k6 scenarios for transfer creation, account lookup, FX quoting, risk
evaluation, and transaction history, with a documented benchmarking
process (hardware, Docker configuration, duration, concurrency) and real
measured results — no invented numbers, ever.

## Phase 6 — Observability

OpenTelemetry distributed tracing, correlation ids propagated through the
Kafka event chain, and Grafana dashboards on top of the Prometheus metrics
already exposed via Spring Actuator
(`transfers_total`, `transfers_failed_total`,
`transfer_processing_duration`, `risk_decisions_total`,
`ledger_entries_total`, `reconciliation_mismatches_total`,
`kafka_consumer_lag` once Kafka exists).

## Smaller items not tied to a phase

- Redis: likely role is caching FX quotes and rate-limiting state, once
  there's a real reason to (the current in-process rate of demo traffic
  doesn't need it). Not adding it speculatively.
- Reconciliation reports are currently computed on demand and cached in
  memory by id (see `ReconciliationController`), not persisted — a
  `reconciliation_reports` table + history view is a natural addition
  once there's a scheduler driving periodic runs.
- Additional risk factors beyond the current five (`UNUSUAL_AMOUNT`,
  `NEW_BENEFICIARY`, `RAPID_FREQUENCY`, `MULTIPLE_FAILED_ATTEMPTS`,
  `NEW_ACCOUNT`) as real scenarios motivate them — not added speculatively
  either.
