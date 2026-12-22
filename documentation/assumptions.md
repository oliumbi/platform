# Implementation assumptions

Assumptions made while starting Phase 3 autonomously; review and adjust as needed.

## Scope and production

- `apps` remains the live production system. No production deployment, database cutover or schema change has been made.
- Schema is frozen at the V001–V017 baseline copied from `apps`; platform migrations are the same baseline and Flyway owns future changes.
- Restore drill remains a prerequisite before any production database cutover/schema cleanup.
- New repos (`standards`, `platform`, `web`, `infrastructure`) are siblings; `standards` acts as the workspace hub until a separate workspace/dev entry point is chosen.
- Release tags use `vMAJOR.MINOR.PATCH`; no release tags have been created yet for the new repos.

## Current implementation boundaries

- `platform` implements:
  - `shared`: request ID, error envelope, validation/unexpected/API exception handling.
  - `assets`: full image/document asset slice (processing/variants/storage, documents, slots, public/admin endpoints, usage/delete guards) with admin mutation audit writes. Image usage queries read site tables via a contained service until cross-module usage APIs exist.
  - `jublawoma`: public reads/submissions plus Studio/admin content CRUD with audit writes (action/entity names follow the Studio TS calls where present). Public image URLs are constructed by web; platform returns `{ id, alt }`.
  - `unclet`: public reads/submissions plus Studio/admin content CRUD with audit writes.
  - `zelglihof`: public reads/reservation/inquiry/newsletter, admin subscriber/campaign flows and Studio content CRUD (promotions/articles/products/variants/reservations/inquiries) with audit writes.
  - `studio`: append-only audit service implementing the `identity.AuditRecorder` port and admin list/filter API; audit rows are written by controllers after successful mutations, in `REQUIRES_NEW`, with failures swallowed so audit cannot fail a mutation.
  - `maintenance`: transactional retention job with advisory lock, configurable windows and optional scheduler. Retention requires DELETE on studio.audit_event via owner/migration role, not the restricted studio runtime role.
  - `messaging`: full queue intake/claim/lease/retry/attempt worker, per-mailbox SMTP transports and message history API. Tests use mocked JavaMailSender; live SMTP/Mailpit verification is still needed.
  - `notifications`: recipient resolution/inbox inserts/email queue dispatch plus account inbox/preferences API.
  - `analytics`: anonymous view counter and traffic summary.
  - `identity`: session create/validate/revoke plus admin account CRUD, admin password reset, permission grant/revoke, self-service profile/password, password policy and session revocation. Admin mutation controllers write audit rows via `AuditRecorder`; self-service profile/password remain unaudited (matching TS). Mobile token flow is not yet ported.
  - `jublawoma`/`unclet`/`zelglihof`: admin content CRUD, newsletter and inquiry mutations write audit rows; generic CRUD actions use `<singular-entity>.<verb>` where the Studio TS did not record an audit call.
- Error vocabulary is intentionally minimal (`auth.unauthorized`, `auth.forbidden`, `validation.failed`, `identity.not_found`, `identity.conflict`, `resource.not_found`, `resource.conflict`, `conflict.stale`, `asset.in_use`, `internal.unexpected`); full contract vocabulary/status mapping and validation metadata are pending.
- Templates are platform-owned resources with logical `@vN` keys for reservation/inquiry/newsletter/campaign/donation emails; full template registry/preview/abuse limits/outbox and notification templates are pending.
- Remaining gaps: audit labels/translations for newly added generic CRUD/asset/subscriber actions, self-service/auth/session audit coverage (not present in TS), notification email templates, full campaign HTML/Markdown parity, live SMTP/Mailpit verification. Web extraction and local infrastructure compose are implemented in the sibling repos; production cutover remains pending owner review.
- Contract shape collisions were resolved with explicit OpenAPI schema names for public vs admin product/variant/inquiry/promotion/donation responses; `openapi/openapi-v1.json` is checked in and mirrored into the web generated client.

## Verification assumptions

- Local PostgreSQL-gated tests require `PLATFORM_TEST_JDBC_URL`, `PLATFORM_TEST_DATABASE_USER`, `PLATFORM_TEST_DATABASE_PASSWORD`; without them integration suites skip locally.
- CI sets those variables with a Postgres 18 service and fails if the integration suite is missing or skipped.
- Local verification runs against a disposable PostgreSQL 18 container matching CI.
- Checkstyle runs in Maven validate; Spring Modulith `ApplicationModules.verify()` runs as a test; JaCoCo generates `target/site/jacoco/index.html`.
- Current self-review baseline: 221 tests, 90.6% line / 70.1% branch coverage; structure and remaining debt are recorded in `documentation/quality-review.md`.

## Security/operations assumptions

- Platform-issued tokens are opaque bearer tokens; TanStack will hold the `__Host-studio_session` cookie and forward the token. No TanStack session store.
- Platform runtime/migration role separation and backup/monitoring/migration exception roles are accepted direction but not yet implemented in deployment config.
- No secrets or production personal data are committed; tests use synthetic data.
