# Platform design

## Modules (Spring Modulith)

Base package `ch.oliumbi.platform`; direct subpackages are modules:

- `shared` — request ID filter, error envelope, API exception handling.
- `assets` — image metadata and public visibility (`ImageEntity`, `ImageRepository`, `AssetsService`, `ImageSummary`). Image bytes/variants storage are still in the legacy assets service and will be ported in the assets slice.
- `identity` — accounts/permissions/sessions (`AccountEntity`, `AccountPermissionEntity`, `AccountSessionEntity`, repositories, `PasswordService`, `TokenService`, `SessionService`, `SessionController`). Platform-issued opaque tokens, BCrypt login, permission lookup on validation.
- `jublawoma` — first site domain module (public read models: events, home/promotions, members, stories). No generic content module; site/product modules own their content and use cases.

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
