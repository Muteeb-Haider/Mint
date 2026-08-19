# Security Policy

## What MINT is

MINT is an open-source **reference implementation and simulator** for
multi-currency transfer processing. It exists to demonstrate correctness
engineering (double-entry accounting, idempotency, concurrency safety,
reconciliation) in a financial-shaped domain.

**MINT is not production banking software.** It has not undergone a
professional security audit, penetration test, or regulatory compliance
review (PCI-DSS, SOC 2, PSD2, etc.). Do not use it to move real money or
store real customer financial data.

## Known limitations

- Authentication is a minimal demo scheme (see `ARCHITECTURE.md`), not a
  hardened identity provider.
- The risk engine is a deterministic, explainable rule set for demonstration
  purposes — it is explicitly **not** a fraud-detection model and makes no
  claims about catching real fraud.
- FX rates are synthetic and deterministic, not sourced from any real market
  data feed.
- No encryption-at-rest is configured for the demo Postgres instance.
- Chaos/failure-simulation endpoints are intentionally destructive to system
  state and must never be enabled outside a local development profile.

## Reporting a vulnerability

If you find a security issue in MINT itself (e.g. an injection vulnerability,
an auth bypass, an idempotency bypass that lets a request debit an account
twice), please open a private GitHub Security Advisory on this repository
rather than a public issue. Include:

- A description of the issue and its impact.
- Steps to reproduce.
- The affected version/commit.

We aim to acknowledge reports within a reasonable timeframe on a best-effort
basis; this is a community project without a dedicated security team or SLA.

## Supported versions

MINT does not yet have tagged releases. Security fixes land on the default
branch.
