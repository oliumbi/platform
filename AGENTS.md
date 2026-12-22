# AGENTS.md

Read `README.md` and the workspace standards (`../standards`) before editing.

## Scope

This repo owns the shared platform backend/API, database/migrations, domain logic, templates, assets, messaging/notifications, sessions and cleanup jobs. It does not own web UI, site-specific presentation/translations or deployment configuration.

## Rules

- One work package per branch/worktree; do not edit other packages or uncommitted user changes.
- No secrets in source/docs/logs; no production data in dev.
- Follow accepted ADRs in `../apps/assessment/adrs/`: Spring Modulith modules, no generic content module, SOLID; JPA default with clear-benefit escape hatches (JdbcClient preferred over jOOQ), code-first OpenAPI, structured error contract, versioned platform-owned templates, platform-issued opaque sessions.
- Schema is frozen during the web/platform split; no schema redesign or unapproved migration changes.
- Module boundaries: no cross-module repository/table access; shared data via public interfaces or deliberate read models.
- Release tags use `vMAJOR.MINOR.PATCH`, never date tags.
- Verification: `.\mvnw.cmd test` (Maven + checkstyle + Modulith verification). Report failures; do not hide skipped suites.
- Record decisions/work/follow-ups in `documentation/`; keep decisions, design, features and operations current; no TODO/FIXME markers.
- Stop and propose when a contract/security/auth decision is unresolved.
