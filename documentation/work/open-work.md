# Open work

Actionable follow-ups and cutover gates for `platform`.

## Build, packaging and verification

- [ ] **Make skipped integration suites visible locally**: `.\mvnw.cmd clean test` passes with the PostgreSQL suites skipped when `PLATFORM_TEST_*` is unset, while CI fails on skipped suites. Provide a local command/script that starts PostgreSQL or reports/fails on skipped integration suites so a local green matches CI evidence.
- [ ] **Reconcile status claims with open gates**: README/quality-review say the codebase is feature-complete while this file and `assumptions.md` still list missing template registry/preview/abuse limits, campaign parity, live SMTP, browser E2E, restore drill, rate limiting and DB-role evidence; update the wording after owner alignment.

## Security and ownership review

- [x] **Database role split** (2026-12-23): migrator/DDL (`PLATFORM_MIGRATION_DATABASE_USER`) and runtime DML-only (`PLATFORM_DATABASE_USER`) roles implemented; local compose `platform-migrate` + `platform-roles` provisions runtime grants/`studio` membership. Verified runtime cannot create tables, has `studio` membership and reads the notification view; `PLATFORM_DATABASE_USER` requires no DDL. Legacy site roles/RLS retired in the later schema-cleanup project.
- [ ] **Schema redesign/consolidation project** (post-cutover, decided 2026-12-25): starts after the stabilization window with restored-copy inventory first, then scope/priority decision; execute the phased [schema evolution plan](schema-evolution.md) — inventory/target model, expand/migrate/contract, retire legacy site roles/RLS and old shapes with restored-copy rehearsal; keep V001–V017 frozen through cutover. Accepted post-cutover debt: template registry/preview, notification templates, campaign parity, content-validation parity, field-error mapping, audit labels.
- [ ] **Production DB role provisioning verification**: run the split-role contract against a production copy during infrastructure extraction: migrator owns schemas/tables/Flyway history and runs `--migrate`; runtime gets DML/sequence grants + `studio` membership; backup/monitoring exceptions configured; verify runtime DDL is denied and restore/retention work.
- [x] **Actuator exposure default**: `management.endpoints.web.exposure.include` defaults to `health` only; `/actuator/prometheus` returns 404 unless explicitly enabled via `MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE=health,prometheus` on the monitoring network.
- [ ] **Rate limiting and request trust** (direction decided 2026-12-23: edge + platform limits; app-level + web side implemented): platform `RateLimitFilter` limits auth session POST (10/min) and public writes (60/min) per client with `429 rate.limited`/`Retry-After` and env config; web maps it to `rate-limited` UX; verified 10×401 then 429 through direct platform and Studio login route. Remaining: Caddy/web edge per-client-IP browser limits (login path strict zone, body limits), trusted client-IP forwarding configuration so platform sees browser clients behind web when desired, and deployment verification/tests.
- [ ] **Observability baseline** (direction decided 2026-12-23): structured request/error logs with request IDs are implemented (MDC `requestId`, console pattern, JSON opt-in `LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs`, unexpected errors log method/path without query); implement alerting/runbooks/owners for platform down/5xx, queue/worker stuck, backup stale, retention failed and disk/media usage, and retention/queue observability.
- [ ] **Contract validation boundary** (direction decided 2026-12-23): web runtime-validates all platform responses; keep platform contract tests/OpenAPI drift checks aligned and ensure stable error/fallback shapes.
- [ ] **Test environment baseline** (direction decided 2026-12-23): compose-backed default verification for integration/browser checks with an explicit fast mode; add the workspace/default script so skipped PostgreSQL suites are visible and CI remains full.

## Portfolio and repository hygiene

- [ ] **Self-contained decision references**: `AGENTS.md`, `README.md` and `documentation/decisions.md` point to `../apps/assessment/adrs/` and the migration plan; move/copy the canonical ADRs and decision index to owning repos or `standards` before `apps` is archived, and keep links valid in an isolated checkout.

## Cutover gates

- [ ] **Restore drill** against a pulled production backup on a fresh host before any database cutover or schema cleanup (ADR-009 prerequisite).
- [ ] **Production infrastructure extraction**: Ansible/Quadlet/Caddy/monitoring/backups/secrets/environment manifest still live in `apps`; production `platform` cannot replace live `apps` until extracted and rehearsed.
- [ ] **Live SMTP/Mailpit integration verification**: tests mock SMTP; verify queue worker, retries and mailboxes against Mailpit/SMTP in a deployed-like stack.
- [ ] **Browser E2E/contract smoke** against a live platform: login/session cookie, degraded pages, uploads, public forms, Studio mutations.
- [ ] **Deploy rehearsal with split DB roles**: prove the contract against a copy of production: migrator owns schemas/tables/Flyway history and runs `--migrate`; runtime role has DML/sequence grants, retention DELETE, and `studio` membership; verify runtime cannot run DDL and backup/monitoring keep explicit read-only access.
- [ ] **One-shot migration rollout gate**: infrastructure must run `platform --migrate` with `PLATFORM_MIGRATION_DATABASE_USER` and fail rollout if migration fails; verify against production Flyway history at V017 and confirm the migrator owns future DDL.
- [ ] **Test environment**: compose-backed default verification for integration/browser checks with explicit fast mode; add workspace/platform script so PostgreSQL suites don't skip silently locally; CI full.

## Contract and parity follow-ups

- [ ] **OpenAPI breaking-change gate**: `OpenApiContractIntegrationTest` prevents drift, but no base-branch breaking-change comparison (e.g. oasdiff) runs in CI yet.
- [ ] **Cross-repo OpenAPI copy check**: the platform spec is copied manually into `../web/packages/platform-client/openapi-v1.json`; add a workspace/CI comparison or publish a versioned contract artifact so platform and web cannot drift silently.
- [x] **Contract validation boundary** (2026-12-23): web implements runtime response validation for all successful JSON platform responses in `@oliumbi/platform-client/src/validate.ts` against checked-in OpenAPI schemas, mapping invalid JSON/shape to generic `internal` AppErrors; platform keeps OpenAPI/error contract compatibility/tests.
- [ ] **Content validation parity check**: web Zod rules and platform Bean Validation/domain rules duplicate UX rules; add a regression check for title/body/date/timestamp/range/link rules (also tracked in web open work).
- [ ] **Server-side field error mapping in web forms**: platform returns field errors, but web currently maps them to generic/field messages; implement translation mapping or record as accepted debt.
- [ ] **Template registry/preview/abuse-limit workflow** and notification email templates.
- [ ] **Full campaign HTML/Markdown parity** and email frame parity.
- [ ] **Audit labels/translations** for newly added generic CRUD/asset/subscriber actions; decide self-service/auth/session audit coverage.
- [ ] **Retention observability/alerting**: expose last successful run/counts for the platform scheduler and verify scheduling in production infrastructure.
