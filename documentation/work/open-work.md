# Open work

Actionable follow-ups and cutover gates for `platform`.

## Build, packaging and verification

- [ ] **Make skipped integration suites visible locally**: `.\mvnw.cmd clean test` passes with the PostgreSQL suites skipped when `PLATFORM_TEST_*` is unset, while CI fails on skipped suites. Provide a local command/script that starts PostgreSQL or reports/fails on skipped integration suites so a local green matches CI evidence.
- [ ] **Reconcile status claims with open gates**: README/quality-review say the codebase is feature-complete while this file and `assumptions.md` still list missing template registry/preview/abuse limits, campaign parity, live SMTP, browser E2E, restore drill, rate limiting and DB-role evidence; update the wording after owner alignment.

## Security and ownership review

- [x] **Database role split** (2026-12-23): migrator/DDL (`PLATFORM_MIGRATION_DATABASE_USER`) and runtime DML-only (`PLATFORM_DATABASE_USER`) roles implemented; local compose `platform-migrate` + `platform-roles` provisions runtime grants/`studio` membership. Verified runtime cannot create tables, has `studio` membership and reads the notification view; `PLATFORM_DATABASE_USER` requires no DDL. Legacy site roles/RLS retired in the later schema-cleanup project.
- [ ] **Schema redesign/consolidation project** (post-cutover, decided 2026-12-25): starts after the stabilization window with restored-copy inventory first, then scope/priority decision; execute the phased [schema evolution plan](schema-evolution.md) — inventory/target model, expand/migrate/contract, retire legacy site roles/RLS and old shapes with restored-copy rehearsal; keep V001–V017 frozen through cutover. Accepted post-cutover debt: template registry/preview, notification templates, campaign parity, content-validation parity, field-error mapping, audit labels.
- [ ] **Production DB role provisioning verification**: extracted Ansible now runs `oliumbi-migrate`, provisions runtime DML-only/monitoring logins and checks non-loopback scram against a production copy in rehearsal; remaining is executing that verification on the test server (runtime DDL denied, retention DELETE, backup/monitoring read-only, restore/globals helper).
- [x] **Actuator exposure default**: `management.endpoints.web.exposure.include` defaults to `health` only; `/actuator/prometheus` returns 404 unless explicitly enabled via `MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE=health,prometheus` on the monitoring network.
- [x] **Rate limiting and request trust** (2026-12-25): platform `RateLimitFilter`, web `rate-limited` mapping and extracted Caddy edge per-client-IP limits/body limits/security headers are implemented; production sets `PLATFORM_RATE_LIMIT_TRUST_FORWARDED_HEADERS=false` because web is the only internal caller (no proxy before Caddy). Remaining: verify in rehearsal.
- [x] **Observability baseline** (2026-12-25): platform request-ID logging/structured opt-in, queue gauges and retention freshness/failure meters are implemented; extracted Prometheus/Alertmanager/Grafana units, 22 rules with runbook links and consolidated dashboard are config-validated (platform down/5xx, queue/worker stuck/failure, backup/host retention stale, disk/DB capacity, TLS). Remaining: live rehearsal verification.
- [x] **Contract validation boundary** (2026-12-25): web runtime-validates platform responses centrally; platform OpenAPI drift gate, workspace OpenAPI copy parity/structural compatibility CLI and generated-client freshness checks are in place.
- [x] **Test environment baseline** (2026-12-25): `verify.mjs` full is compose-backed default with integration/browser/degraded checks and disposable PostgreSQL (363 tests / 0 skipped locally); `--fast` explicit no-Docker; local workspace-check reports 3 design pin failures from untouched v0.23.0 design WIP; CI confirmation after push/tags remains.

## Portfolio and repository hygiene

- [ ] **Self-contained decision references**: `AGENTS.md`, `README.md` and `documentation/decisions.md` point to `../apps/assessment/adrs/` and the migration plan; move/copy the canonical ADRs and decision index to owning repos or `standards` before `apps` is archived, and keep links valid in an isolated checkout.

## Cutover gates

- [ ] **Restore drill** against a pulled production backup on a fresh host before any database cutover or schema cleanup (ADR-009 prerequisite).
- [x] **Production infrastructure extraction** (2026-12-25): Ansible/Quadlet (`oliumbi-*` distinct from legacy `apps-*`)/Caddy/monitoring/backup/restore-globals/release manifests now live in `infrastructure` and validate locally/CI; production `apps` remains untouched until test-server rehearsal and same-host cutover.
- [x] **Live SMTP/Mailpit integration verification (local stack)** (2026-12-25): `scripts/browser-smoke.mjs` drives public newsletter/contact/Uncle-T forms through the platform worker to Mailpit with live SMTP delivery, including newsletter confirmation -> confirm page -> welcome mail; real-provider SMTP delivery remains a test-server rehearsal gate.
- [x] **Browser E2E/contract smoke** (2026-12-25): `browser-smoke.mjs` covers login/session cookie, degraded pages, Studio browser image upload, public forms, logout, and cross-origin fetch 403 CSRF rejections; run by `verify.mjs`.
- [ ] **Deploy rehearsal with split DB roles**: run the extracted Ansible stack against a copy of production on the test server: migrator owns schemas/tables/Flyway history and runs `--migrate`; runtime role has DML/sequence grants, retention DELETE and `studio` membership; verify runtime cannot run DDL, monitoring login/logout, backup/restore/globals helper and fresh backup.
- [ ] **One-shot migration rollout gate**: extracted `oliumbi-migrate`/deploy gate is implemented and syntax/config-validated; verify it on the test server against production Flyway history at V017 and confirm the migrator owns future DDL.
- [ ] **Test environment**: `verify.mjs` full is the compose-backed default (integration/browser checks pass locally; `--fast` explicit no-Docker); local `workspace-check` currently reports design pin drift from untouched design v0.23.0 WIP; on disposable Postgres integration suites run; CI full green to confirm after push/tags.

## Contract and parity follow-ups

- [x] **OpenAPI breaking-change gate + copy check** (2026-12-25): `OpenApiContractIntegrationTest` prevents drift; `infrastructure/scripts/openapi-compat.mjs` compares structural breaking changes in workspace-check/verify (10 tests); workspace-check enforces platform/web OpenAPI copy parity and web CI/verify enforce generated `schema.d.ts` freshness. Remaining: explicit base-SHA wiring in platform PR CI.
- [ ] **Content validation parity check**: web Zod rules and platform Bean Validation/domain rules duplicate UX rules; add a regression check (also tracked in web open work).
- [ ] **Server-side field error mapping in web forms**: platform returns field errors, but web currently maps them to generic/field messages; implement translation mapping or record as accepted debt (accepted post-cutover debt per 2026-12-25 decision).
- [ ] **Template registry/preview/abuse-limit workflow** and notification email templates (accepted post-cutover debt).
- [x] **Full campaign HTML/Markdown parity and per-site email design** (2026-12-25): `messaging.api.EmailHtml` renders inline-styled HTML in each site's own design (Zelglihof newsletter/campaign/reservation confirmation, Uncle-T inquiry confirmation, Jublawoma/OliUmbi palettes) and Studio's design for operational notifications sent to Studio accounts; campaign/test bodies render the web simple-Markdown dialect (safe links, headings, lists, quotes, rules, escaping); live SMTP/Mailpit delivery verified through the local workspace browser smoke.
- [ ] **Audit labels/translations** for newly added generic CRUD/asset/subscriber actions; decide self-service/auth/session audit coverage (accepted post-cutover debt).
- [x] **Retention observability/alerting** (2026-12-25): platform exposes last-success/failure metrics; extracted `alerts.yml` alerts `RetentionStale` (8-day weekly tolerance) and `RetentionFailures`, dashboard panels show freshness/24h failures; production scheduling/config is in `ansible/roles/app/templates/env-platform.j2`.
