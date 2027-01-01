# Platform design

## Modules (Spring Modulith)

Base package `ch.oliumbi.platform`; direct subpackages are modules, each split into meaningful subpackages (no flat module packages):

- `shared.web` - request ID filter, error envelope, API exception handling (named interface `web`).
- `shared.studio` - shared Studio paging/sort/parsing/validation helpers and archive request (named interface `studio`).
- `identity` - `api` public contract: accounts/permissions/sessions (`AccountService`, `PermissionService`, `SessionService`, `IdentityAuthorization`, `AuditRecorder`, `ActorResponse`, DTOs); `web` controllers (`ProfileController`, `SessionController`, `StudioAccountController`, `StudioPermissionController`); `data` entities/repositories; `security` BCrypt/token/password policy; `domain` input normalization; `config`.
- `assets` - `api` public contract (`AssetsService`, `ImageSummary`, asset DTOs); `web` split public/Studio controllers (`Public*Controller`, `Studio*Controller`) and content response; `service` document/slot/deletion/usage services; `image` image processing/decoding/sizing; `storage` local blob storage, path safety and orphan cleanup; `data` entities/repositories; `config`.
- `messaging` - `api` public queue/template/email contract (`QueueService`, `TemplateService`, `EmailMessage`); `web` `StudioMessageController`; `service` history/detail service; `config`, `data`, `delivery`, `domain`, `intake`, `metrics`, `processing`.
- `notifications` - `api` public dispatch contract (`NotificationsService`, `NotificationContent`, `NotificationRecipient`, DTOs); `data` entities/repositories incl. JPA account preferences; `service` preference/access services; `web` `AccountNotificationsController`.
- `analytics` - `api` request DTO, `service` traffic/view logic (aggregate SQL read model), `web` `PublicAnalyticsController` + `StudioTrafficController`.
- `studio` - `api` audit DTO, `audit` JPA-backed append-only audit service implementing `identity.api.AuditRecorder` (failure-swallowing, `REQUIRES_NEW`), `web` `StudioAuditController`.
- `maintenance` - `config` retention properties/configuration, `retention` service/repository/scheduler/result (bulk cleanup SQL) and Prometheus retention freshness/failure meters.
- `jublawoma` - feature packages `events`, `home`, `promotions`, `members`, `stories`, `donations`; public `*Controller` and domain `*StudioController`/`*StudioService` classes are co-located per feature; standard Studio CRUD uses JPA, public aggregate/submission flows keep documented special SQL.
- `unclet` - feature packages `showcases`, `reviews`, `inquiries`, `service`; public/Studio controllers and JPA Studio services per feature; public submission idempotency keeps documented `ON CONFLICT` SQL.
- `zelglihof` - feature packages `publicread`, `products`, `articles`, `promotions`, `reservations`, `inquiries`, `newsletter/subscriber`, `newsletter/campaign`; Studio CRUD uses JPA; campaign/subscriber locking/consent/delivery and public read models keep documented special SQL.

Rules: cross-module Java imports only through named-interface packages (`identity.api`, `assets.api`, `messaging.api`, `notifications.api`, `shared.web`, `shared.studio`); Spring Modulith verification runs in tests. Spring Modulith only verifies Java imports, so cross-schema SQL is restricted to the declared read-model/retention/notification allowlist (`AssetUsageService`, `DocumentSlotRepository`, `RetentionCleanupRepository`, `NotificationsService`, `AccountNotificationRepository`, `CampaignRepository`) enforced by `ModuleTableOwnershipTest`. Studio endpoints live under `/api/v1/studio/...`, public endpoints under `/api/v1/public/...`.

## Persistence and schema

- PostgreSQL; Flyway migrations in `src/main/resources/db/migration` (V001-V017 baseline copied from `apps`). The one-shot `--migrate` command applies migrations before app startup and retries its initial connection (default 60 retries every 2s) so boot-order startup cannot race PostgreSQL readiness; startup migration is disabled by default (`PLATFORM_FLYWAY_ENABLED` false, tests opt in).
- JPA/Hibernate with `ddl-auto: validate`; entities map to existing schema; Flyway is the schema source of truth. Standard Studio CRUD and preferences use Spring Data JPA repositories with pessimistic locks and optimistic `updatedAt` checks; `JdbcTemplate` is reserved for aggregate/read-model queries, `ON CONFLICT` idempotency, stock/donation locks, bulk retention cleanup and cross-module usage reads, each with a nearby rationale comment.
- Split database roles (2026-12-23): `PLATFORM_DATABASE_USER` is runtime DML-only (no DDL/ownership; `studio` membership for `studio.notification_recipient`/legacy RLS compatibility); `PLATFORM_MIGRATION_DATABASE_USER` owns schemas/tables/Flyway history and is used only by one-shot `--migrate`. Legacy site roles/RLS remain frozen until schema cleanup and are retired there; application authorization/tests enforce site scoping. Local compose provisions roles via `platform-migrate` + `platform-roles`; production provisions the same contract (verified on the test server, restored production backup and 2027-01-01 production cutover).
- Retention is enabled by default (`PLATFORM_RETENTION_ENABLED` opt-out): weekly sweep plus hourly expired-session purge (`identity.account_session` past `expires_at + 30 days`). Runtime role has `UPDATE` revoked on `studio.audit_event` (append-only); retention keeps `DELETE`.
- Schema remains at the V001–V017 baseline after the production cutover; schema redesign/cleanup is a separate post-stabilization project.

## API and errors

- Base path `/api/v1`; code-first OpenAPI via springdoc (`/v3/api-docs`, Swagger UI `/docs`; both enabled only in the `dev` profile); checked-in spec `openapi/openapi-v1.json`; generated web client types; `OpenApiContractIntegrationTest` fails on spec drift in CI.
- Malformed client input (validation, type mismatch, missing parameter, unreadable JSON, unknown sort) maps to `400 validation.failed`; unknown paths map to `404 resource.not_found`; wrong methods/media types map to `405`/`415`/`406 validation.failed`; oversized uploads map to `413 asset.upload_too_large`. Pageable requests are capped at 100.
- Studio endpoints live under `/api/v1/studio/...` with `*StudioController` classes; public endpoints under `/api/v1/public/...` with `*Controller` classes; self-service account endpoints under `/api/v1/account/...`.
- Read models are use-case oriented; e.g. `GET /api/v1/public/jublawoma/events?page=0`, `GET /api/v1/public/jublawoma/home`.
- Error envelope: `{ error: { code, message, requestId, fields[], details } }`; stable codes include `auth.unauthorized`, `auth.forbidden`, `validation.failed`, `rate.limited`, `identity.not_found`, `identity.conflict`, `resource.not_found`, `resource.conflict`, `conflict.stale`, `asset.in_use`, `internal.unexpected`.
- Request ID filter sets/returns `X-Request-Id`, request attribute and SLF4J MDC `requestId`; console log pattern includes `[requestId]`; production can opt into JSON structured logs with `LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs`. Unexpected error logs include method/path without query strings or PII.
- Rate limiting: `shared.web.RateLimitFilter` fixed-window per-client limits for auth session POST and public writes; `429 rate.limited` with `Retry-After` and error envelope; web forwards the first Caddy `X-Forwarded-For` value and production enables trusted forwarded headers only on the private platform network.

## Remaining foundations / gaps

- Accepted post-cutover debt: full template registry/preview/abuse limits, notification email templates, audit labels/translations, self-service/auth audit coverage and full server-side field-error mapping.
- Production cutover operations and records live in `../infrastructure`; the test-server rehearsal (2026-12-30) and same-host production cutover (2027-01-01) passed, followed by owner acceptance and real-provider SMTP delivery (production-domain DNS-01 renewal smoke check and stabilization cleanup remain).
