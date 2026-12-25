# Implementation assumptions

Assumptions made while starting Phase 3 autonomously; review and adjust as needed.

## Scope and production

- `apps` remains the live production system. No production deployment, database cutover or schema change has been made.
- Schema is frozen at the V001–V017 baseline copied from `apps`; platform migrations are the same baseline and Flyway owns future changes.
- Restore drill remains a prerequisite before any production database cutover/schema cleanup; the test-host archive drill and a production-backup offline drill (restored only on a disposable local target) passed on 2026-12-23 (see `../infrastructure/documentation/runbooks/restore.md`), while full from-zero-host acceptance remains open.
- New repos (`standards`, `platform`, `web`, `infrastructure`) are siblings; `standards` remains the handbook, and `infrastructure/compose.local.yaml` is the local workspace entry point for now (no separate workspace/bootstrap repo).
- Release tags use `vMAJOR.MINOR.PATCH`; no release tags have been created yet for the new repos.

## Current implementation boundaries

- `platform` implements:
  - `shared`: `web` request ID/error envelope/API exception handling and `studio` shared paging/validation helpers (`StudioSupport`, `ArchiveRequest`).
  - `assets`: full image/document asset slice (processing/variants/storage, documents, slots, split public/Studio controllers, usage/delete guards) with Studio mutation audit writes. Image usage queries read site tables via a contained service until cross-module usage APIs exist.
  - `jublawoma`: public reads/submissions plus Studio content CRUD with audit writes (action/entity names follow the Studio TS calls where present). Standard Studio CRUD uses JPA; public aggregate/submission flows keep documented special SQL. Public image URLs are constructed by web; platform returns `{ id, alt }`.
  - `unclet`: public reads/submissions plus Studio content CRUD with audit writes; Studio CRUD uses JPA, public submission idempotency keeps documented `ON CONFLICT` SQL.
  - `zelglihof`: public reads/reservation/inquiry/newsletter, Studio subscriber/campaign flows and Studio content CRUD (promotions/articles/products/variants/reservations/inquiries) with audit writes; Studio CRUD uses JPA, newsletter locking/consent/delivery and public read models keep documented special SQL.
  - `studio`: JPA-backed append-only audit service implementing the `identity.AuditRecorder` port and Studio list/filter API; audit rows are written by controllers after successful mutations, in `REQUIRES_NEW`, with failures swallowed so audit cannot fail a mutation.
  - `maintenance`: transactional retention job with advisory lock, configurable windows and scheduler enabled by default; includes queue/message/audit/notification/analytics/subscriber/inquiry/reservation/commitment cleanup plus expired-session purge (`expires_at < now() - 30 days`). Runtime DML role has cross-schema DML grants, so retention deletes directly across module schemas.
  - `messaging`: full queue intake/claim/lease/retry/attempt worker, per-mailbox SMTP transports and message history API under `/api/v1/studio/messages`. Tests use mocked JavaMailSender; live SMTP/Mailpit verification is still needed.
  - `notifications`: recipient resolution/inbox inserts/email queue dispatch plus account inbox/preferences API; account preferences use JPA, recipient view resolution keeps documented read-model SQL.
  - `analytics`: anonymous view counter and Studio traffic summary (aggregate SQL read model).
  - `identity`: session create/validate/revoke plus Studio account CRUD, password reset, permission grant/revoke, self-service profile/password, password policy and session revocation. Studio mutation controllers write audit rows via `AuditRecorder`; self-service profile/password remain unaudited (matching TS). Mobile token flow is not yet ported.
  - `jublawoma`/`unclet`/`zelglihof`: Studio content CRUD, newsletter and inquiry mutations write audit rows; generic CRUD actions use `<singular-entity>.<verb>` where the Studio TS did not record an audit call.
- API naming: Studio endpoints live under `/api/v1/studio/...` with `*StudioController` classes in domain feature packages; public endpoints under `/api/v1/public/...` with `*Controller` classes; self-service account endpoints under `/api/v1/account/...`.
- Error vocabulary is intentionally minimal (`auth.unauthorized`, `auth.forbidden`, `validation.failed`, `identity.not_found`, `identity.conflict`, `resource.not_found`, `resource.conflict`, `conflict.stale`, `asset.in_use`, `internal.unexpected`); full contract vocabulary/status mapping and validation metadata are pending.
- Templates are platform-owned resources with logical `@vN` keys for reservation/inquiry/newsletter/campaign/donation emails; full template registry/preview/abuse limits/outbox and notification templates are pending.
- HTML emails use site-specific inline-styled designs (`messaging.api.EmailHtml`): public site mail follows that site's identity (Zelglihof newsletter/campaign/reservation confirmation, Uncle-T inquiry confirmation) and operational notifications to Studio accounts use Studio's identity; campaign bodies render the web simple-Markdown dialect with escaping and safe links. Remaining gaps: audit labels/translations for newly added generic CRUD/asset/subscriber actions, self-service/auth/session audit coverage (not present in TS), notification email templates, live SMTP/Mailpit verification. Web extraction and local infrastructure compose are implemented in the sibling repos; production cutover remains pending owner review.
- Contract shape collisions were resolved with explicit OpenAPI schema names for public vs Studio product/variant/inquiry/promotion/donation responses; `openapi/openapi-v1.json` is checked in and mirrored into the web generated client.

## Verification assumptions

- Local PostgreSQL-gated tests require `PLATFORM_TEST_JDBC_URL`, `PLATFORM_TEST_DATABASE_USER`, `PLATFORM_TEST_DATABASE_PASSWORD`; without them integration suites skip locally.
- CI sets those variables with a Postgres 18 service and fails if the integration suite is missing or skipped.
- Local verification runs against a disposable PostgreSQL 18 container matching CI.
- Checkstyle runs in Maven validate; Spring Modulith `ApplicationModules.verify()` runs as a test; JaCoCo generates `target/site/jacoco/index.html`.
- Current self-review baseline: 363 tests, 94.9% line / 78.9% branch coverage, Spotless/Checkstyle/PMD clean; structure and remaining debt are recorded in `documentation/quality-review.md`.
- Static analysis is intentionally low-noise: Spotless (Palantir Java Format) + Checkstyle + PMD default ruleset without `UnusedPrivateMethod`; SpotBugs/nullness tools are not CI gates. PIT mutation testing is configured for local/periodic runs (unit suite by default, explicit integration-gated runs when needed).

## Security/operations assumptions

- Platform-issued tokens are opaque bearer tokens; TanStack will hold the `__Host-studio_session` cookie and forward the token. No TanStack session store.
- Platform runtime (`PLATFORM_DATABASE_USER`, DML-only) and one-shot migration (`PLATFORM_MIGRATION_DATABASE_USER`, DDL/owner) use separate database roles; local compose provisions both (`platform-migrate`, `platform-roles`). Legacy site roles/RLS stay frozen until schema cleanup retires them; backup/monitoring remain explicit deployment exceptions. Production values come from the infrastructure/vault contract; no secrets or production personal data are committed, and tests use synthetic data.
- Malformed client requests are client errors (`400 validation.failed`; unknown path `404 resource.not_found`; wrong method/media type `405`/`415`/`406 validation.failed`; oversized uploads `413 asset.upload_too_large`), not unhandled 500s; Springdoc is disabled outside the `dev` profile; Pageable max size is 100.
- Modulith verifies Java imports; `ModuleTableOwnershipTest` enforces the declared cross-schema SQL allowlist. Production cutover still requires full from-zero-host restore acceptance, infrastructure extraction, deeper browser E2E and live SMTP verification.
