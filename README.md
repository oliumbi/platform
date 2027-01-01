# Platform

Shared multi-project backend/API for OliUmbi projects.

**Status:** Platform implementation owns domain slices, persistence, sessions, assets, messaging/notifications, templates, analytics, audit and retention with PostgreSQL integration tests; `web` and `infrastructure` siblings consume the platform API/local stack. The same-host production cutover executed on 2027-01-01 (platform `v1.0.1`, web `v1.0.0`, infrastructure/Caddy `v1.0.4`) after a first attempt rolled back cleanly to legacy; owner end-user acceptance passed on 2027-01-01 (sites/media, Studio, image upload, real-provider SMTP delivery via forms and Studio) and the post-test backup was verified with the production recovery identity. Production runs the split stack with legacy `apps` artifacts/backups preserved through stabilization as the rollback line. Schema stays at the V017 baseline; post-cutover schema cleanup is a separate project. The 2026-12-30 split-parity audit fixes and 2026-12-31 cross-review hardening (Flyway connection retries for boot-order safety, real concurrent session race tests) are implemented and verified; `v0.1.0` is pre-release validation only, platform `v1.0.0` is immutable and the current release line is platform `v1.0.1`, web `v1.0.0`, infrastructure/Caddy `v1.0.4`. A production-copy V012→V017 migration/role verification, a disposable-target archive drill, the production-backup restore, the test-server cutover/legacy-rollback/reboot drill and the production cutover passed (see `infrastructure/documentation/runbooks/restore.md` and `cutover.md`); the production-domain DNS-01 renewal smoke check and stabilization cleanup remain gates.

## What this repo owns

- Domain rules, use cases, validation, transactions and persistence
- Identity/sessions, assets, messaging/notifications, templates, content/submissions, analytics, cleanup jobs
- PostgreSQL schema/migrations and OpenAPI contract
- Spring Modulith module boundaries

It does **not** own browser UI, site-specific presentation/translations, deployment configuration or secrets.

## Requirements

- JDK 25
- Maven 3.10.0 (wrapper pins it)

## Commands

```powershell
.\mvnw.cmd test              # Spotless check, Checkstyle, PMD, Modulith, tests, JaCoCo report
.\mvnw.cmd clean test        # same from a clean target directory
.\mvnw.cmd spotless:apply    # format Java with Palantir Java Format
.\mvnw.cmd org.pitest:pitest-maven:mutationCoverage   # unit-test mutation report in target/pit-reports
.\mvnw.cmd spring-boot:run -Dspring-boot.run.arguments=--migrate  # one-shot Flyway migration, then exit
.\mvnw.cmd spring-boot:run   # requires a migrated PostgreSQL and env vars (no startup migration)
```

PostgreSQL-gated integration tests run when `PLATFORM_TEST_JDBC_URL` (plus `PLATFORM_TEST_DATABASE_USER`/`PLATFORM_TEST_DATABASE_PASSWORD`) is set; otherwise they are skipped locally. CI sets the URL and fails if any suite skips. The JaCoCo report is written to `target/site/jacoco/index.html`; the current review baseline and package structure are recorded in [documentation/quality-review.md](documentation/quality-review.md). The default PIT run mutates all production classes against the fast unit suite and excludes `*IntegrationTest`; for a slower integration-gated run set the PostgreSQL variables and override `-DexcludedTestClasses=` plus `-DtargetClasses=...`/`-DtargetTests=...`.

Migrations are no longer applied by application startup by default: run the one-shot `--migrate` command (the Docker image accepts the same argument) before starting the app. Integration tests opt into startup Flyway through Maven Surefire so they continue to apply V001-V017 from zero.

## Configuration

Environment variables (defaults for local development only):

- `DATABASE_URL` — PostgreSQL URL without `jdbc:` prefix (e.g. `postgresql://localhost:5432/apps`)
- `PLATFORM_DATABASE_USER` / `PLATFORM_DATABASE_PASSWORD` — runtime DML login role (no DDL/ownership; member of `studio` for the `studio.notification_recipient` view and legacy RLS compatibility)
- `PLATFORM_MIGRATION_DATABASE_USER` / `PLATFORM_MIGRATION_DATABASE_PASSWORD` — migration/DDL role used only by the one-shot `--migrate` command (schema/table owner or superuser)
- `PLATFORM_FLYWAY_ENABLED` — defaults to `false`; only tests/migration tooling opt in
- `PLATFORM_RETENTION_ENABLED` — defaults to `true`; weekly full retention sweep plus hourly expired-session purge
- `MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE` — actuator exposure; defaults to `health` only (enable `prometheus` only on the private monitoring network)
- `PLATFORM_RATE_LIMIT_ENABLED` (default `true`), `PLATFORM_RATE_LIMIT_LOGIN_PER_MINUTE` (default `10`), `PLATFORM_RATE_LIMIT_PUBLIC_WRITES_PER_MINUTE` (default `60`), `PLATFORM_RATE_LIMIT_TRUST_FORWARDED_HEADERS` (default `false`) — app-level fixed-window limits for `/api/v1/auth/sessions` POST and non-read `/api/v1/public/**` writes; returns `429 rate.limited` + `Retry-After`. Production sets trusted forwarding `true` only on the private platform network where web is the caller and forwards the first Caddy `X-Forwarded-For` value; never enable it on a publicly reachable port.
- `MESSAGING_SENDER_EMAIL` — mailbox sender; must match the outgoing sender used by site services (dev and production set `root@oliumbi.ch`). The newsletter mailbox uses `MESSAGING_NEWSLETTER_SENDER_EMAIL`. `EmailDelivery` rejects mismatched senders as `INVALID_SENDER`; the site-service defaults are only fallbacks and must not replace this configuration.
- `MESSAGING_WORKER_INITIAL_DELAY_MS` — defaults to `0` (immediate intake/delivery start, matching legacy)
- `SPRING_PROFILES_ACTIVE=dev` — enables `/v3/api-docs` and `/docs` locally; disabled by default in production

Secrets never live in this repo; production values come from the infrastructure/vault contract.

## Database

Flyway migrations are copied from the current `apps` baseline (`V001`–`V017`) into `src/main/resources/db/migration`; the schema remains at this V017 baseline after the production cutover. The schema is owned by this repo going forward; schema cleanup/redesign is a separate post-stabilization project.

Accepted database-role decision (2026-12-23): **split migrator and runtime roles**. `PLATFORM_MIGRATION_DATABASE_USER` owns schemas/tables/Flyway history and runs only the one-shot `--migrate` command; `PLATFORM_DATABASE_USER` is the runtime DML login role (no DDL/ownership), granted `SELECT/INSERT/UPDATE/DELETE` on all schema tables/sequences and `studio` membership so `studio.notification_recipient` and legacy RLS policies keep working until schema cleanup. Per-site legacy roles/RLS are not a runtime isolation boundary and are retired in the later schema-cleanup project; application authorization and tests enforce site scoping. Local compose runs `platform-migrate` then `platform-roles` (`infrastructure/postgres/runtime-role.sql`) before platform. Production provisions the same two-role contract via Ansible (verified on the test server, restored production backup and 2027-01-01 cutover); backup and read-only monitoring remain separate explicit exceptions. App startup does not migrate by default. The runtime role's `UPDATE` privilege on `studio.audit_event` is revoked (append-only audit); `DELETE` remains only for platform retention until the post-cutover schema cleanup moves retention to the migrator role.

## Current API endpoints

- `GET /api/v1/public/jublawoma/events?page=0` — running/upcoming Jublawoma events ordered by start date, 30 per page, `{ items, nextPage }`.
- `GET /api/v1/public/jublawoma/home` — aggregated home read model: `{ nextEvent, promotions }` (active promotions, newest first).
- `GET /api/v1/public/jublawoma/members` — ordered roster with leadership flag and public image metadata.
- `GET /api/v1/public/jublawoma/stories?page=0` — published stories (published_on <= today), 30 per page, public image metadata.
- `GET /api/v1/public/jublawoma/stories/{slug}` — published story detail, cover, body/author and gallery.
- `GET /api/v1/public/jublawoma/donations` — active donation window and item availability with exact decimal remaining.
- `POST /api/v1/public/jublawoma/donation-commitments` — idempotent donation commitment with item lock, exact decimal capacity/increment checks, honeypot, notification inbox/email and versioned template.
- `GET /api/v1/public/unclet/showcases?page=0` — published showcases with bounded plain-text excerpt and public image metadata.
- `GET /api/v1/public/unclet/showcases/{slug}` — showcase detail, body, public image and gallery descriptions.
- `GET /api/v1/public/unclet/reviews?page=0` — visible reviews, newest first.
- `POST /api/v1/public/unclet/inquiries` — idempotent public inquiry submission with honeypot, notification inbox/email and confirmation queue.
- `POST /api/v1/public/unclet/reviews` — idempotent moderation-hidden review submission.
- `GET /api/v1/studio/messages`, `GET /api/v1/studio/messages/{id}`, `GET /api/v1/studio/messages/summary?correlationId=` — delivery history/detail/summary (session token + `studio.admin`).
- `POST /api/v1/public/analytics/views` — anonymous page-view counter upsert; `GET /api/v1/studio/traffic?site=&days=` — zero-filled traffic summary (site manager/admin).
- `GET /api/v1/account/notifications`, `/summary`, `POST /{id}/read`, `POST /read-all`, `GET/PUT /api/v1/account/notification-preferences` — account inbox and channel preferences (site-permission scoped).
- `POST /api/v1/public/zelglihof/reservations` — transactional public reservation with row lock, submission idempotency, honeypot, stock decrement, notification inbox/queue emails and versioned templates.
- `GET /api/v1/public/zelglihof/products`, `/products/{id}`, `/promotions`, `/latest`, `/latest/{slug}` — public product availability/variants, active promotions, published articles/gallery.
- `POST /api/v1/public/zelglihof/inquiries` — contact inquiry submission with idempotency/honeypot/notification.
- `POST /api/v1/public/zelglihof/newsletter/subscriptions`, `/confirmations/{token}`, `/unsubscribes/{token}` — subscriber confirmation/welcome/unsubscribe flows with versioned templates and newsletter mailbox.
- Admin Zelglihof subscribers/campaigns under `/api/v1/studio/zelglihof/...`; Jublawoma/Unclet content CRUD under `/api/v1/studio/{jublawoma,unclet}/...` (session token + site manager/studio.admin).
- `POST /api/v1/auth/sessions` — platform-issued opaque session token (`{ token, expiresAt, actor }`); TanStack holds the cookie only.
- `GET /api/v1/auth/session` — validate Bearer token and return current actor/permissions.
- `DELETE /api/v1/auth/session` — revoke the current session token (idempotent).
- `GET/POST /api/v1/studio/accounts`, `GET/PUT/DELETE /api/v1/studio/accounts/{id}` — admin account management (requires `studio.admin`); includes password reset and permission grant/revoke endpoints.
- `GET/PUT /api/v1/account/profile`, `PUT /api/v1/account/password` — self-service profile/password for any authenticated account; profile cannot change `enabled`.
- `GET /api/v1/public/assets/images/{id}?size=xl` — public image content with visibility enforcement.
- `GET /api/v1/public/assets/image-meta?ids=...` — public image alt metadata.
- `GET /api/v1/public/assets/documents/{id}` — public document content.
- `GET /api/v1/public/jublawoma/documents/{slot}` — stable document slot resolution/proxy; unassigned slots return `404`, while an assigned slot whose document is hidden/deleted returns `410` so web does not fall back to the bundled static PDF.
- Admin assets/documents/slots under `/api/v1/studio/assets/...` (session token + site manager/studio.admin).
- `GET /api/v1/studio/audit?site=&limit=` — append-only audit trail (session token + `studio.admin`); successful Studio mutations across identity, assets and site modules write audit rows.
- `GET /actuator/health`
- `GET /v3/api-docs` (OpenAPI, code-first via springdoc; dev profile only); Swagger UI at `/docs` (dev profile only); checked-in spec at `openapi/openapi-v1.json`
- Messaging delivery worker claims queued rows, renders/attempts SMTP delivery per mailbox, retries/leases and records attempts/history; tests mock the SMTP transport and live Mailpit delivery is verified by the workspace browser smoke.

## Module and package structure

Modules are direct subpackages of `ch.oliumbi.platform`; each module uses meaningful subpackages instead of a flat package.

- `shared/web` - request ID, bearer parsing, timestamp formatting, API headers/filters and error envelope/API error handling (named interface `web`).
- `shared/studio` - shared Studio paging/parsing/validation helpers (`StudioSupport`, `DatabaseClock`, `ArchiveRequest`, named interface `studio`).
- `identity` - `api` (public accounts/sessions/permissions contract + DTOs, named interface `api`), `web` (`ProfileController`, `SessionController`, `StudioAccountController`, `StudioPermissionController`), `data` (entities/repositories), `security` (password/token policy), `domain` (input normalization), `config`.
- `assets` - `api` (public `AssetsService`/`ImageSummary` + asset DTOs, named interface `api`), `web` (split `Public*Controller`/`Studio*Controller` + content response), `service` (document/slot/deletion/usage services), `image` (processing/decoding/sizing), `storage` (local blob storage, path safety, orphan cleanup), `data` (entities/repositories), `config`.
- `messaging` - `api` (public queue/template/email contract, named interface `api`), `web` (`StudioMessageController`), `service` (history/detail service), `config`, `data`, `delivery`, `domain`, `intake`, `metrics`, `processing`.
- `notifications` - `api` (public dispatch contract + response/preference DTOs, named interface `api`), `data` (entities/repositories incl. JPA preferences), `service` (preference/access services), `web` (`AccountNotificationsController`).
- `analytics` - `api`, `service`, `web` (`PublicAnalyticsController`, `StudioTrafficController`).
- `studio` - `api`, `audit` (JPA-backed append-only audit service implementing `identity.api.AuditRecorder`), `web` (`StudioAuditController`).
- `maintenance` - `config`, `retention`.
- `jublawoma` - feature packages `events`, `home`, `promotions`, `members`, `stories`, `donations`; public `*Controller` and domain `*StudioController`/`*StudioService` classes live in each feature package.
- `unclet` - feature packages `showcases`, `reviews`, `inquiries`, `service`.
- `zelglihof` - feature packages `publicread`, `products`, `articles`, `promotions`, `reservations`, `inquiries`, `newsletter/subscriber`, `newsletter/campaign`.

Studio endpoints live under `/api/v1/studio/...`; public endpoints under `/api/v1/public/...` (or `/api/v1/account/...` for self-service). Standard CRUD uses Spring Data JPA/Hibernate; `JdbcTemplate` is reserved for aggregate/read-model, locking, idempotent `ON CONFLICT`, bulk cleanup and other special queries with a nearby rationale comment.

Rules: cross-module Java imports only through named-interface packages (`identity.api`, `assets.api`, `messaging.api`, `notifications.api`, `shared.web`, `shared.studio`); module internals stay package-private where possible; Spring Modulith verification runs in tests. Because Modulith only checks Java imports, cross-schema SQL is restricted to the declared read-model/retention/notification allowlist in `AssetUsageService`, `DocumentSlotRepository`, `RetentionCleanupRepository`, `NotificationsService`, `AccountNotificationRepository` and `CampaignRepository`, enforced by `ModuleTableOwnershipTest`.

## Contracts and decisions

- [documentation/](documentation/README.md) — decisions, design, features and operations
- Standards: `../standards` (`AGENTS.md`, `verification.md`)
- Migration plan/ADRs: `../apps/assessment/adrs/` and `../apps/documentation/work/backend-platform-migration-plan.md`
- [LICENSE](LICENSE) — MIT code license.

Error envelope: stable codes, English developer message, requestId; web owns user-facing translations.
- Release tags: `vMAJOR.MINOR.PATCH`.
