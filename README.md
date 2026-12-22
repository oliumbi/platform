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

## Configuration

Environment variables (defaults for local development only):

- `DATABASE_URL` — PostgreSQL URL without `jdbc:` prefix (e.g. `postgresql://localhost:5432/apps`)
- `PLATFORM_DATABASE_USER` / `PLATFORM_DATABASE_PASSWORD`

Secrets never live in this repo; production values come from the infrastructure/vault contract.

## Current walking-skeleton endpoints

- `GET /api/v1/public/jublawoma/events` — placeholder aggregated read model; returns an empty page until the real read model is wired.
- `GET /actuator/health`
- `GET /v3/api-docs` (OpenAPI, code-first via springdoc); Swagger UI at `/docs`

## Module structure

- `shared` — request ID/error envelope/API error handling shared infrastructure.
- `jublawoma` — first vertical-slice module (public events read model placeholder).

Spring Modulith module verification runs in tests.

## Contracts and decisions

- Standards: `../standards` (`AGENTS.md`, `verification.md`)
- Migration plan/ADRs: `../apps/assessment/adrs/` and `../apps/documentation/work/backend-platform-migration-plan.md`
- Error envelope: stable codes, English developer message, requestId; web owns user-facing translations.
- Release tags: `vMAJOR.MINOR.PATCH`.
