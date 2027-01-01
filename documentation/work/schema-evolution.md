# Schema redesign and consolidation plan

Status: planned after the production cutover. The production cutover executed on
2027-01-01 (owner acceptance passed) and the schema remains at the V001–V017
baseline during the stabilization window; no schema redesign, destructive
rename, table consolidation or legacy role/RLS removal was part of cutover work.

**Decided 2026-12-25:** start the schema project after the post-cutover
stabilization window; begin with inventory on a restored copy, then decide the
priority/scope (legacy role/RLS retirement versus table/ownership
consolidation) from those findings rather than committing to a redesign now.

## Why after cutover

Cutover needed to prove the extracted runtime, roles, restore path and feature
parity against the production baseline. Changing table ownership/structure or
retiring legacy roles/RLS during the same window would mix deployment risk with
data-migration risk and make rollback to `apps` harder. The cutover succeeded on
2027-01-01 and the V017 baseline stays the rollback-compatible contract until
the replacement stack has passed stabilization.

## Design constraints to preserve

- Flyway owns schema history; migrations are additive/expand-migrate-contract,
  never destructive-first, and are tested from V017 and from a restored
  production snapshot.
- Module ownership stays explicit: cross-module Java imports only through
  `*.api`/named-interface packages; cross-schema SQL stays in the declared
  `ModuleTableOwnershipTest` allowlist until replaced by explicit read-model
  contracts.
- Split database roles remain: migrator/DDL owner runs migrations; runtime is
  DML-only with `studio` membership; backup/monitoring stay explicit read-only
  exceptions.
- Schema changes for new features after cutover use new additive migrations
  (V018+); they do not silently fold into this cleanup project.

## Phased approach

1. **Inventory and target model**
   - Use a restored production copy, not live data.
   - Inventory tables/columns/constraints/indexes, ownership, data classes/PII,
     retention, cross-schema reads and legacy roles/RLS policies.
   - Decide target schema boundaries and conventions (site/shared ownership,
     IDs/timestamps, audit/retention, archive/delete, constraints) in ADRs.
2. **Design review and migration plan**
   - Produce the table mapping, ownership map, compatibility window, rollback
     assumptions and verification queries.
   - Explicitly decide how to retire V001/V013 legacy NOLOGIN site roles/RLS
     without weakening application-enforced authorization.
3. **Expand and migrate**
   - Add new structures/constraints/indexes with additive Flyway migrations.
   - Backfill with idempotent scripts, dual-read/dual-write or compatibility
     views where needed; reconcile row counts, checksums, constraints and
     application reads/writes against the restored snapshot.
4. **Contract and retire**
   - Remove legacy paths in small work packages after the new shapes are proven;
     update repositories, `ModuleTableOwnershipTest` allowlist, docs and
     infrastructure role scripts together.
   - Drop old roles/policies/tables only after backup, restore and observation
     evidence; keep rollback/restore runbooks current.

## Feature changes during and after stabilization

- **During stabilization:** no schema redesign; the schema stays at the V017
  baseline. Template registry/preview, notification templates, campaign parity,
  validation parity, field-error mapping and audit labels are accepted
  post-cutover debt.
- **After stabilization:** new features land as normal small changes using
  additive schema migrations where needed; schema consolidation runs as its own
  tracked project so feature work is not blocked behind a large schema rewrite.
- Breaking API/schema changes require a recorded decision and versioning plan,
  not a silent cleanup change.

## Open decisions

- Exact stabilization window duration and start date of the schema project.
- Whether legacy site schemas stay separate or consolidate per module domain
  after inventory.
- Whether/when to retire legacy site roles/RLS versus replace RLS with a
  different policy model.
