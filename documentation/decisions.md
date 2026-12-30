# Platform decisions

Accepted direction for this repo. Detailed migration ADRs live in `../apps/assessment/adrs/` until the assessment archive is split; new repo-local decisions should be appended here.

| Decision | Direction | Source |
| --- | --- | --- |
| Platform shape | One shared Spring Boot 4.1.2 / Java 25 modular monolith; Spring Modulith verification; no generic content module; SOLID; domain/site modules | ADR-001 |
| Persistence | JPA/Hibernate default; JdbcClient preferred escape hatch for clear-benefit read models; jOOQ must prove value over JdbcClient; Flyway owns schema | ADR-002 |
| API contract | Code-first OpenAPI 3.1 via springdoc; `/api/v1`; use-case/read-model endpoints; generated TS client consumed by web | ADR-003 |
| Sessions | Platform owns sessions and issues opaque token; TanStack holds/forwards cookie only; CSRF at TanStack; spike open questions | ADR-004 |
| Errors/validation | Platform owns validation rules; structured stable error codes with English developer messages; web translates UI/errors; mandatory fallback | ADR-005 |
| Templates | Platform owns versioned localized email/notification templates; `<project>.<domain>.<event>@v<major>` naming; rendered snapshot/abbreviation; outbox | ADR-006 |
| Assets/documents | Platform owns storage/metadata/variants/alt/usage/deletion; web-facing URLs via proxy initially | ADR-007 |
| Degraded mode | Static/legal pages in web; dynamic content unavailable on platform outage; fail-fast degraded UI | ADR-008 |
| Migrations/DB roles | Platform owns Flyway history from V017; one-shot migration command; backup/monitoring explicit exceptions; cleanup in platform | ADR-009 |
| Workspace/repos | Staged split; platform first; web extracted after thin; infrastructure later; semantic release tags `vMAJOR.MINOR.PATCH` | ADR-010/012 |
| Standards/design | Minimal standards/handbook; design language/tokens/docs; no forced component library | ADR-011 |
| Release compatibility | Versioned API; backward-compatible additions per case; consumer inventory; environment manifest pins images | ADR-012 |

## Current repo-local decisions

- Schema is frozen at the V001–V017 baseline through the web/platform split; no schema redesign yet.
- Database migrations are owned in `src/main/resources/db/migration` (Flyway default) from the copied baseline.
- Read models return image metadata `{ id, alt }` from the `assets` module; public URL construction remains a web/asset contract decision.
- Documentation folder is mandatory for every project (decisions, design, features, operations).
- Studio is the product name for the authenticated administration surface: Studio endpoints live under `/api/v1/studio/...`, controllers are named `*StudioController` and live in their domain feature package; public controllers are named `*Controller` in the same feature package.
- Cross-cutting Studio validation/paging/formatting helpers live in `shared.studio.StudioSupport`; Studio authorization uses `identity.api.IdentityAuthorization.requireManager(authorization, site)`.
- Standard CRUD uses Spring Data JPA/Hibernate entities and repositories; `JdbcTemplate` is reserved for aggregate/read-model, locking, bulk cleanup and other special queries with a nearby rationale comment.
- Java formatting is owned by Spotless + Palantir Java Format (120 columns, four-space indent, close to IntelliJ default); `spotless:check` runs in Maven `validate`.
- Low-noise static analysis is Checkstyle + PMD default ruleset minus `UnusedPrivateMethod` (JPA callbacks); SpotBugs is evaluated ad hoc, not a build gate, and no nullness annotation framework is imposed.
- Mutation testing uses PIT over all production classes with the unit suite by default; integration-gated mutation runs are explicit/local, not a CI gate.
- Split database roles (2026-12-23): `PLATFORM_DATABASE_USER` is the runtime DML-only login role (no DDL/ownership, `studio` role membership for `studio.notification_recipient` and legacy RLS compatibility); `PLATFORM_MIGRATION_DATABASE_USER` is the migrator/DDL owner/superuser used only by one-shot `--migrate`. Local compose provisions both (`platform-migrate`, `platform-roles`); production must match. Legacy per-site roles/RLS remain frozen until schema cleanup, where they are retired; site scoping stays application-enforced/tests.
- Migrations run through a one-shot `--migrate` command with the migration role before app startup; `spring.flyway.enabled` defaults to false and tests opt in. Production deploys trigger the migration job and gate rollout on it.
- Actuator exposure defaults to `health` only; `prometheus` is enabled explicitly via `MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE=health,prometheus` only on the private monitoring network.
- Logging (2026-12-23): `RequestIdFilter` populates MDC `requestId`, the console pattern includes it, and unexpected error logs include method/path (no query strings/secrets); `LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs` opts into JSON structured logs. Alert/dashboard ownership remains infrastructure work.
- Rate limiting/abuse (owner decision 2026-12-23, client identity updated 2026-12-30): edge/Caddy/web enforce browser client-IP limits; platform `RateLimitFilter` enforces fixed-minute limits per client (`POST /api/v1/auth/sessions` 10/min, non-read `/api/v1/public/**` writes 60/min by default), returns `429 rate.limited` + `Retry-After` and standard error envelope/requestId. Web forwards the first Caddy `X-Forwarded-For` value; production sets `PLATFORM_RATE_LIMIT_TRUST_FORWARDED_HEADERS=true` only on the private platform network where web is the only caller (the platform port is not published), while the default stays `false`. Maven Surefire disables it for integration suites. Web maps 429/`rate.limited` to `rate-limited` pages/login copy. See `operations.md`.
- Retention is enabled by default (`PLATFORM_RETENTION_ENABLED` opt-out): a weekly Sunday 04:00 sweep covers all documented windows; expired-session purge (`identity.account_session` where `expires_at < now() - 30 days`, matching legacy SessionPurgeService) also runs hourly so session cleanup does not wait for the weekly sweep. Campaign delivery still derives `sent`/`failed` from messaging rows; zero-recipient and pre-V015 queued rows stay `queued`, and after 180-day message retention a delivered campaign falls back to `queued` (accepted until the post-cutover terminal-status schema change), while delivery pending counts do not report purged recipients as pending.
- Modulith verifies Java imports; cross-schema SQL is additionally restricted by `ModuleTableOwnershipTest` to declared read-model/retention/notification files (`AssetUsageService`, `DocumentSlotRepository`, `RetentionCleanupRepository`, `NotificationsService`, `AccountNotificationRepository`, `CampaignRepository`).
- Split parity decisions (owner decisions 2026-12-30): transactional and campaign email copy/plain text matches the legacy wording/templates while keeping the new themed HTML structure; public form validation mirrors the legacy web Zod contracts in domain/request validation while keeping the checked-in OpenAPI request schemas compatible; audit rows are append-only for the runtime role (`UPDATE` revoked; retention keeps `DELETE` until schema cleanup moves retention to the migrator role).
- Springdoc `/v3/api-docs` and `/docs` are disabled by default and enabled only in the `dev` profile. Platform CI runs `OpenApiContractIntegrationTest` against PostgreSQL so the checked-in spec cannot drift; web CI checks generated client freshness.
- Malformed client requests map to `400 validation.failed` (including validation/type/missing parameter/unreadable JSON/unknown sort), unknown paths to `404 resource.not_found`, wrong methods/media types to `405`/`415`/`406 validation.failed`, and oversized uploads to `413 asset.upload_too_large`; Pageable requests are capped at 100 (`spring.data.web.pageable.max-page-size`).
- OpenAPI spec changes that alter the contract require syncing `../web/packages/platform-client/openapi-v1.json` and regenerating the web client; a breaking-change gate (e.g. oasdiff) remains open work.
- Local workspace entry point is `../infrastructure/compose.local.yaml`; `standards` stays the handbook and no separate bootstrap/workspace repo is introduced for now (closes the ADR-010 workspace question pragmatically).
