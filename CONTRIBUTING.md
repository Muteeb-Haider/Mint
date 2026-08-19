# Contributing to MINT

Thanks for your interest in MINT. This document covers how to get set up and
what's expected of a contribution.

## Getting set up

See `README.md` → "Getting Started" for running the backend and its test
suite locally. In short:

```bash
cd backend
./gradlew build
```

## Ground rules

1. **Money correctness is non-negotiable.** Any change touching `Money`,
   the ledger, transfer orchestration, or idempotency must come with tests
   that would fail without the change, and must not weaken any existing
   invariant test.
2. **No floating-point money.** `double`/`float` must never represent a
   monetary amount, rate, or fee. Use `BigDecimal` with the currency's
   defined scale.
3. **Explain non-obvious decisions.** If a change makes a real architectural
   choice (locking strategy, event ordering, rounding behavior), record it
   as a short entry in `DECISIONS.md` (or a full ADR under `docs/adr/` for
   larger decisions).
4. **Keep layers separate.** Domain code (`com.mint.domain`) must not depend
   on Spring, JPA, or Kafka types — it should be testable as plain Java.
   Infrastructure adapters implement the ports defined in
   `com.mint.application.port`.
5. **Small, reviewable PRs.** Prefer several focused PRs over one large one.

## Tests

- `./gradlew test` runs the fast, Docker-free suite (domain unit tests,
  application-layer tests against in-memory adapters, MockMvc web tests).
- `./gradlew integrationTest` runs Testcontainers-backed tests against a real
  Postgres instance — requires Docker.
- New behavior needs a test. Bug fixes need a regression test that fails on
  the old code.

## Commit messages

Use a short imperative summary line, e.g. `fix(ledger): reject unbalanced
transactions before persistence`. Explain *why* in the body when the change
isn't self-evident from the diff.

## Pull requests

- Describe what changed and why.
- Note any tests you added and whether you ran the Docker-dependent
  integration suite.
- Link related issues.

## Reporting bugs / proposing features

Open a GitHub issue. For anything touching money movement, include a
concrete example (amounts, currencies, expected vs. actual ledger state).
