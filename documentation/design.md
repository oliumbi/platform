# Platform design

## Modules (Spring Modulith)

Base package `ch.oliumbi.platform`; direct subpackages are modules:

- `shared` - request ID filter, error envelope, API exception handling.
- `identity` - accounts/permissions/sessions (`AccountEntity`, `AccountPermissionEntity`, `AccountSessionEntity`, repositories, `PasswordService`, `TokenService`, `SessionService`, `SessionController`, account/permission controllers/services, password validator). Platform-issued opaque tokens, BCrypt login, permission lookup on validation, admin account management, self-service profile/password and the `AuditRecorder` port.
- `assets` - full image/document asset slice: image processing/variants/storage, documents, public content/meta routes, admin upload/visibility/alt/usage/delete, Jublawoma document slots and restrictive deletion guards; image usage queries read site tables via a contained service until cross-module usage APIs exist.
- `messaging` - queue intake, versioned template rendering, full delivery worker/claim/lease/retry/attempt state machine, per-mailbox SMTP transports (`default`, `zelglihof-newsletter`), message history/detail/summary API and Prometheus metrics. Default worker initial delay 30s to avoid background delivery during tests; configure `messaging.worker.initial-delay-ms` as needed.
- `notifications` - recipient resolution from `studio.notification_recipient`, notification inbox inserts/read state/preferences API and email queue dispatch.
- `analytics` - anonymous view counter upsert and traffic summary queries.
- `studio` - append-only audit event service implementing `identity.AuditRecorder` (failure-swallowing, `REQUIRES_NEW`) and admin audit list API.
- `maintenance` - platform-owned retention job (`RetentionService`, configurable `RetentionProperties`, optional scheduler).
- `jublawoma` - public events/home/promotions/members/stories/donations reads and donation commitment submission; Studio admin CRUD with site-scoped authorization, optimistic `updatedAt` conflicts and audit writes.
- `unclet` - public showcases/reviews reads and inquiry/review submissions; Studio admin CRUD with audit writes.
- `zelglihof` - public product/promotion/article reads, reservation/inquiry/newsletter flows; admin subscriber/campaign flows and Studio content CRUD with audit writes; versioned template resources.

Rules: no cross-module repository/table access; public module APIs/read models only; Spring Modulith verification runs in tests.

## Persistence and schema

- PostgreSQL; Flyway migrations in `src/main/resources/db/migration` (V001-V017 baseline copied from `apps`).
- JPA/Hibernate with `ddl-auto: validate`; entities map to existing schema; Flyway is the schema source of truth.
- Runtime/migration role separation is planned; current local/test config uses a single Postgres URL/user.
- Schema is frozen through the web/platform split.

## API and errors

- Base path `/api/v1`; code-first OpenAPI via springdoc (`/v3/api-docs`, Swagger UI `/docs`); checked-in spec `openapi/openapi-v1.json`; generated web client types.
- Read models are use-case oriented; e.g. `GET /api/v1/public/jublawoma/events?page=0`, `GET /api/v1/public/jublawoma/home`.
- Error envelope: `{ error: { code, message, requestId, fields[], details } }`; stable codes include `auth.unauthorized`, `auth.forbidden`, `validation.failed`, `identity.not_found`, `identity.conflict`, `resource.not_found`, `resource.conflict`, `conflict.stale`, `asset.in_use`, `internal.unexpected`.
- Request ID filter sets/returns `X-Request-Id` and request attribute.

## Remaining foundations / gaps

- Full template registry/preview/abuse limits and notification email templates.
- Live SMTP/Mailpit verification and full campaign HTML/Markdown parity.
- Migration execution/roles separation and production backup/monitoring contracts.
- Browser E2E/contract automation against the live platform (manual local smoke and web unit/contract tests exist).
