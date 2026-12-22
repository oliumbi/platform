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
  - `assets`: image metadata/public visibility only. Image bytes, variants, upload/storage, documents/slots and deletion/usage cleanup remain in the legacy assets service until the assets slice.
  - `jublawoma`: public events, home aggregate, members, stories list read models. Story detail/gallery, donations, submissions and Studio CRUD are not yet ported. Public image URLs are constructed by web; platform returns `{ id, alt }`.
  - `identity`: session create/validate/revoke only (BCrypt login, opaque token hashed with SHA-256, 7-day expiry, permission lookup on validation). Account CRUD/profile/password/permissions administration, audit, purge and mobile token flow are not yet ported.
- Error vocabulary is intentionally minimal (`auth.unauthorized`, `validation.failed`, `internal.unexpected`); full contract vocabulary/status mapping and validation metadata are pending.
- Templates/notifications/outbox, messaging/queue delivery, transactional public submissions, analytics, cleanup jobs and Studio/reporting APIs are still legacy; the next slices must port them with parity/concurrency tests.
- `web` and `infrastructure` are documentation placeholders; extraction waits until the web layer is thin and infrastructure contracts are proven.

## Verification assumptions

- Local PostgreSQL-gated tests require `PLATFORM_TEST_JDBC_URL`, `PLATFORM_TEST_DATABASE_USER`, `PLATFORM_TEST_DATABASE_PASSWORD`; without them integration suites skip locally.
- CI sets those variables with a Postgres 18 service and fails if the integration suite is missing or skipped.
- Local verification used a disposable PostgreSQL 17 container because the existing image was available; CI targets PostgreSQL 18. Migration compatibility should be rechecked against 18 in CI.
- Checkstyle runs in Maven validate; Spring Modulith `ApplicationModules.verify()` runs as a test.

## Security/operations assumptions

- Platform-issued tokens are opaque bearer tokens; TanStack will hold the `__Host-studio_session` cookie and forward the token. No TanStack session store.
- Platform runtime/migration role separation and backup/monitoring/migration exception roles are accepted direction but not yet implemented in deployment config.
- No secrets or production personal data are committed; tests use synthetic data.
