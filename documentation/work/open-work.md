# Open work

Actionable follow-ups and cutover gates for `platform`.

## Build, packaging and verification

- [ ] **Fix the image build and prove the local stack**: `Dockerfile` copies `pom.xml` and `checkstyle.xml` but not `pmd-ruleset.xml`; the image build command (`mvn -DskipTests package`) fails at `pmd:check` because the ruleset is missing (reproduced with the Dockerfile file set). Copy the ruleset and add an image-build plus boot/health smoke gate in CI with `infrastructure`.
- [ ] **Remove the tracked build log**: `target-unclet-test-compile.log` is committed at the repository root; remove it.
- [ ] **Make skipped integration suites visible locally**: `.\mvnw.cmd clean test` passes with the PostgreSQL suites skipped when `PLATFORM_TEST_*` is unset, while CI fails on skipped suites. Provide a local command/script that starts PostgreSQL or reports/fails on skipped integration suites so a local green matches CI evidence.
- [ ] **Reconcile status claims with open gates**: README/quality-review say the codebase is feature-complete while this file and `assumptions.md` still list missing template registry/preview/abuse limits, campaign parity, live SMTP, browser E2E, restore drill, rate limiting and DB-role evidence; update the wording after owner alignment.

## Security and ownership review

- [ ] **Revisit the single runtime/migration database user before cutover**: the current accepted decision collapses runtime DML and migration/DDL ownership onto `PLATFORM_DATABASE_USER` and leaves legacy site roles/RLS inert. Runtime code can read/write every schema including `identity.account`, future migrations need ownership/superuser, and the module table-ownership test only scans source text. Owner decision pending: at minimum split migrator/DDL from runtime, keep read-only monitoring, and decide whether site roles/RLS are retired or restored in schema cleanup.
- [ ] **Rate limiting, request trust and actuator exposure**: platform has no in-app rate limiting; production limits live in `apps` Caddy and the new browser→web→platform topology changes the client IP platform sees. Define ownership with `web` and `infrastructure`, add a distinct rate-limit error contract/UX, and restrict `/actuator/prometheus` (currently exposed unauthenticated by `management.endpoints.web.exposure.include`) in the deployment contract.
- [ ] **Decide logging/observability baseline**: document structured request/error log fields, health/metrics exposure, retention/queue/worker alerts and who owns the dashboards after infrastructure extraction.

## Portfolio and repository hygiene

- [ ] **Self-contained decision references**: `AGENTS.md`, `README.md` and `documentation/decisions.md` point to `../apps/assessment/adrs/` and the migration plan; move/copy the canonical ADRs and decision index to owning repos or `standards` before `apps` is archived, and keep links valid in an isolated checkout.

## Cutover gates

- [ ] **Restore drill** against a pulled production backup on a fresh host before any database cutover or schema cleanup (ADR-009 prerequisite).
- [ ] **Production infrastructure extraction**: Ansible/Quadlet/Caddy/monitoring/backups/secrets/environment manifest still live in `apps`; production `platform` cannot replace live `apps` until extracted and rehearsed.
- [ ] **Live SMTP/Mailpit integration verification**: tests mock SMTP; verify queue worker, retries and mailboxes against Mailpit/SMTP in a deployed-like stack.
- [ ] **Browser E2E/contract smoke** against a live platform: login/session cookie, degraded pages, uploads, public forms, Studio mutations.
- [ ] **Deploy rehearsal with single platform DB user**: prove the contract against a copy of production: DML grants for all tables/sequences, retention DELETE permissions, `studio` membership for `studio.notification_recipient`, and **ownership/DDL rights for future migrations** (`ALTER TABLE`/`CREATE`). Either make the platform user the schema/database owner (or superuser), or record explicit ownership of every schema/table transferred to it; DML grants alone cannot run future DDL.
- [ ] **One-shot migration rollout gate**: infrastructure must run `platform --migrate` and fail rollout if migration fails; verify against production Flyway history at V017 and confirm the platform user can execute future DDL.

## Contract and parity follow-ups

- [ ] **OpenAPI breaking-change gate**: `OpenApiContractIntegrationTest` prevents drift, but no base-branch breaking-change comparison (e.g. oasdiff) runs in CI yet.
- [ ] **Cross-repo OpenAPI copy check**: the platform spec is copied manually into `../web/packages/platform-client/openapi-v1.json`; add a workspace/CI comparison or publish a versioned contract artifact so platform and web cannot drift silently.
- [ ] **Runtime response validation consistency**: web only runtime-validates Zelglihof responses; align the boundary guarantee with `web` (platform contract tests/E2E and/or web response validation) and correct docs that imply run-time validation everywhere.
- [ ] **Content validation parity check**: web Zod rules and platform Bean Validation/domain rules duplicate UX rules; add a regression check for title/body/date/timestamp/range/link rules (also tracked in web open work).
- [ ] **Server-side field error mapping in web forms**: platform returns field errors, but web currently maps them to generic/field messages; implement translation mapping or record as accepted debt.
- [ ] **Template registry/preview/abuse-limit workflow** and notification email templates.
- [ ] **Full campaign HTML/Markdown parity** and email frame parity.
- [ ] **Audit labels/translations** for newly added generic CRUD/asset/subscriber actions; decide self-service/auth/session audit coverage.
- [ ] **Retention observability/alerting**: expose last successful run/counts for the platform scheduler and verify scheduling in production infrastructure.
