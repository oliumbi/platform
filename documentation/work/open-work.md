# Open work

Actionable follow-ups and cutover gates for `platform`.

## Cutover gates

- [ ] **Restore drill** against a pulled production backup on a fresh host before any database cutover or schema cleanup (ADR-009 prerequisite).
- [ ] **Production infrastructure extraction**: Ansible/Quadlet/Caddy/monitoring/backups/secrets/environment manifest still live in `apps`; production `platform` cannot replace live `apps` until extracted and rehearsed.
- [ ] **Live SMTP/Mailpit integration verification**: tests mock SMTP; verify queue worker, retries and mailboxes against Mailpit/SMTP in a deployed-like stack.
- [ ] **Browser E2E/contract smoke** against a live platform: login/session cookie, degraded pages, uploads, public forms, Studio mutations.
- [ ] **Deploy rehearsal with single platform DB user**: prove the non-owner grant contract (schema/table privileges + `studio` membership for `studio.notification_recipient`) against a copy of production, including retention DELETE permissions.
- [ ] **One-shot migration rollout gate**: infrastructure must run `platform --migrate` and fail rollout if migration fails; verify against production Flyway history at V017.

## Contract and parity follow-ups

- [ ] **OpenAPI breaking-change gate**: `OpenApiContractIntegrationTest` prevents drift, but no base-branch breaking-change comparison (e.g. oasdiff) runs in CI yet.
- [ ] **Content validation parity check**: web Zod rules and platform Bean Validation/domain rules duplicate UX rules; add a regression check for title/body/date/timestamp/range/link rules.
- [ ] **Server-side field error mapping in web forms**: platform returns field errors, but web currently maps them to generic/field messages; implement translation mapping or record as accepted debt.
- [ ] **Template registry/preview/abuse-limit workflow** and notification email templates.
- [ ] **Full campaign HTML/Markdown parity** and email frame parity.
- [ ] **Audit labels/translations** for newly added generic CRUD/asset/subscriber actions; decide self-service/auth/session audit coverage.
- [ ] **Retention observability/alerting**: expose last successful run/counts for the platform scheduler and verify scheduling in production infrastructure.
- [ ] **Production deployment rehearsal** with the single platform DB user and one-shot migration gate; confirm non-owner grants/`studio` membership if the user does not own the database.
- [ ] **Content validation drift check**: compare web Zod rules with platform Java validation boundaries and fail on divergence (also tracked in web open work).
