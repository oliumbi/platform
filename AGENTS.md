# AGENTS.md

Read `README.md` and the workspace standards (`../standards`) before editing.

## Scope

This repo owns the shared platform backend/API, database/migrations, domain logic, templates, assets, messaging/notifications, sessions and cleanup jobs. It does not own web UI, site-specific presentation/translations or deployment configuration.

## Rules

- One work package per branch/worktree; do not edit other packages or uncommitted user changes.
- No secrets in source/docs/logs; no production data in dev.
- Follow accepted ADRs in `../apps/assessment/adrs/`: Spring Modulith modules, no generic content module, SOLID; JPA default with clear-benefit escape hatches (JdbcClient preferred over jOOQ), code-first OpenAPI, structured error contract, versioned platform-owned templates, platform-issued opaque sessions.
- Schema remains at the V001–V017 baseline after the production cutover; no schema redesign or unapproved migration changes until the post-stabilization schema project.
- Module boundaries: Spring Modulith verifies Java imports only; cross-module imports go through `*.api` `@NamedInterface` packages only (`identity.api`, `assets.api`, `messaging.api`, `notifications.api`, `shared.web`, `shared.studio`). Cross-schema SQL is restricted to the declared read-model/retention/notification allowlist in `AssetUsageService`, `DocumentSlotRepository`, `RetentionCleanupRepository`, `NotificationsService`, `AccountNotificationRepository` and `CampaignRepository`, enforced by `ModuleTableOwnershipTest`; add a deliberate entry there for any new cross-module read model. Each module uses meaningful subpackages (layered for platform modules, feature-based for site modules); do not add new flat packages directly under a module.
- Release tags use `vMAJOR.MINOR.PATCH`, never date tags.
- Verification: `.\mvnw.cmd clean test` (Maven + Checkstyle + Modulith verification + JaCoCo report). Integration suites require `PLATFORM_TEST_JDBC_URL`, `PLATFORM_TEST_DATABASE_USER`, `PLATFORM_TEST_DATABASE_PASSWORD`; CI uses PostgreSQL 18 and fails if suites skip. Report failures; do not hide skipped suites.
- Coverage: JaCoCo report at `target/site/jacoco/index.html`; keep overall line coverage above the majority baseline and add tests for changed behavior (current review metrics in `documentation/quality-review.md`).
- Record decisions/work/follow-ups in `documentation/`; keep decisions, design, features, operations, assumptions and the quality review current; no TODO/FIXME markers.
- Stop and propose when a contract/security/auth decision is unresolved.
