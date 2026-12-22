# Platform

Shared multi-project backend/API for OliUmbi projects.

**Status:** Walking skeleton — Phase 3 foundation started. Domain migration has not started; schema is frozen at the current V017 baseline until the web/platform split.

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
.\mvnw.cmd test          # compile, checkstyle, Modulith verification, tests
.\mvnw.cmd spring-boot:run   # requires a migrated PostgreSQL and env vars
```

PostgreSQL-gated integration tests run when `PLATFORM_TEST_JDBC_URL` (plus `PLATFORM_TEST_DATABASE_USER`/`PLATFORM_TEST_DATABASE_PASSWORD`) is set; otherwise they are skipped locally. CI must set the URL and fail if any suite skips.

## Configuration

Environment variables (defaults for local development only):

- `DATABASE_URL` — PostgreSQL URL without `jdbc:` prefix (e.g. `postgresql://localhost:5432/apps`)
- `PLATFORM_DATABASE_USER` / `PLATFORM_DATABASE_PASSWORD`

Secrets never live in this repo; production values come from the infrastructure/vault contract.

## Database

Flyway migrations are copied from the current `apps` baseline (`V001`–`V017`) into `src/main/resources/db/migration`; schema stays frozen at this baseline through the web/platform split. The schema is still owned by this repo going forward; schema cleanup is a later project.

## Current walking-skeleton endpoints

- `GET /api/v1/public/jublawoma/events?page=0` — running/upcoming Jublawoma events ordered by start date, 30 per page, `{ items, nextPage }`.
- `GET /api/v1/public/jublawoma/home` — aggregated home read model: `{ nextEvent, promotions }` (active promotions, newest first).
- `GET /api/v1/public/jublawoma/members` — ordered roster with leadership flag and public image metadata.
- `GET /api/v1/public/jublawoma/stories?page=0` — published stories (published_on <= today), 30 per page, public image metadata.
- `POST /api/v1/auth/sessions` — platform-issued opaque session token (`{ token, expiresAt, actor }`); TanStack holds the cookie only.
- `GET /api/v1/auth/session` — validate Bearer token and return current actor/permissions.
- `DELETE /api/v1/auth/session` — revoke the current session token (idempotent).
- `GET /actuator/health`
- `GET /v3/api-docs` (OpenAPI, code-first via springdoc); Swagger UI at `/docs`

Story detail/gallery and image bytes/variants are next; the assets bytes slice is still in the legacy service.

## Module structure

- `shared` — request ID/error envelope/API error handling shared infrastructure.
- `assets` — image metadata/public visibility read model (`ImageEntity`, `AssetsService`); image bytes/variants port pending.
- `jublawoma` — first vertical-slice module (public events/home/promotions read models; JPA entity/repository/service/controller).

Spring Modulith module verification runs in tests.

## Contracts and decisions

- [documentation/](documentation/README.md) — decisions, design, features and operations
- Standards: `../standards` (`AGENTS.md`, `verification.md`)
- Migration plan/ADRs: `../apps/assessment/adrs/` and `../apps/documentation/work/backend-platform-migration-plan.md`
- Error envelope: stable codes, English developer message, requestId; web owns user-facing translations.
- Release tags: `vMAJOR.MINOR.PATCH`.
