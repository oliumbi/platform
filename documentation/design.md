# Platform design

## Modules (Spring Modulith)

Base package `ch.oliumbi.platform`; direct subpackages are modules:

- `shared` — request ID filter, error envelope, API exception handling.
- `assets` — full image/document asset slice: image processing/variants/storage, documents, public content/meta routes, admin upload/visibility/alt/usage/delete, Jublawoma document slots and restrictive deletion guards; image usage queries read site tables via a contained service until cross-module usage APIs exist.
- `messaging` — queue message insertion (`QueueService`), versioned template rendering (`TemplateService`), full delivery worker/intake/retry/lease/attempt state machine, per-mailbox SMTP transports (`default`, `zelglihof-newsletter`), message history/detail/summary API and Prometheus metrics. Default worker initial delay 30s to avoid background delivery during tests; configure `messaging.worker.initial-delay-ms` as needed.
- `notifications` — recipient resolution from `studio.notification_recipient`, notification inbox inserts/read state/preferences API and email queue dispatch (`NotificationsService`, `NotificationsController`).
- `analytics` — anonymous view counter upsert and traffic summary queries (`AnalyticsService`, `AnalyticsController`).
- `studio` — append-only audit event service/list API (`AuditService`, `AuditController`).
- `maintenance` — platform-owned retention job (`RetentionService`, configurable `RetentionProperties`, optional scheduler).
- `identity` — accounts/permissions/sessions (`AccountEntity`, `AccountPermissionEntity`, `AccountSessionEntity`, repositories, `PasswordService`, `TokenService`, `SessionService`, `SessionController`, account/permission controllers/services, password validator). Platform-issued opaque tokens, BCrypt login, permission lookup on validation, admin account management and self-service profile/password.
- `jublawoma` — public read models: events, home/promotions, members, stories list/detail/gallery, donations/item availability; donation commitment submission with item lock/idempotency/decimal capacity.
- `unclet` — public read models: showcases (list/detail/gallery), visible reviews.
- `zelglihof` — public reservation, product/promotion/article reads, contact inquiry, newsletter signup/confirm/unsubscribe, admin subscriber/campaign flows; entities/repositories and template resources.
- `jublawoma` / `unclet` — public reads/submissions plus Studio/admin content CRUD with site-scoped authorization and optimistic updatedAt conflict handling.

Rules: no cross-module repository/table access; public module APIs/read models only; Spring Modulith verification runs in tests.

## Persistence and schema

- PostgreSQL; Flyway migrations in `src/main/resources/db/migration` (V001–V017 baseline copied from `apps`).
- JPA/Hibernate with `ddl-auto: validate`; entities map to existing schema; Flyway is the schema source of truth.
- Runtime/migration role separation is planned; current local/test config uses a single Postgres URL/user.
- Schema is frozen through the web/platform split.

## API and errors

- Base path `/api/v1`; code-first OpenAPI via springdoc (`/v3/api-docs`, Swagger UI `/docs`).
- Read models are use-case oriented; e.g. `GET /api/v1/public/jublawoma/events?page=0`, `GET /api/v1/public/jublawoma/home`.
- Error envelope: `{ error: { code, message, requestId, fields[], details } }`; `validation.failed`, `internal.unexpected` implemented; stable vocabulary/status mapping still to extend.
- Request ID filter sets/returns `X-Request-Id` and request attribute.

## Future foundations (accepted ADRs, not yet implemented)

- Session/token/CSRF spike (ADR-004), versioned platform templates/outbox (ADR-006), assets bytes/variants (ADR-007), migration command/roles (ADR-009), error/validation contract expansion (ADR-005), generated OpenAPI client proof (ADR-003).
