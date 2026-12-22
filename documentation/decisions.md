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
- Walking-skeleton read models return image metadata `{ id, alt }` from the `assets` module; public URL construction remains a web/asset contract decision.
- Documentation folder is mandatory for every project (decisions, design, features, operations).
- Studio is the product name for the authenticated administration surface: Studio endpoints live under `/api/v1/studio/...`, controllers are named `*StudioController` and live in their domain feature package; public controllers are named `*Controller` in the same feature package.
- Cross-cutting Studio validation/paging/formatting helpers live in `shared.studio.StudioSupport`; Studio authorization uses `identity.api.IdentityAuthorization.requireManager(authorization, site)`.
- Standard CRUD uses Spring Data JPA/Hibernate entities and repositories; `JdbcTemplate` is reserved for aggregate/read-model, locking, bulk cleanup and other special queries with a nearby rationale comment.
- Java formatting is owned by Spotless + Palantir Java Format (120 columns, four-space indent, close to IntelliJ default); `spotless:check` runs in Maven `validate`.
- Low-noise static analysis is Checkstyle + PMD default ruleset minus `UnusedPrivateMethod` (JPA callbacks); SpotBugs is evaluated ad hoc, not a build gate, and no nullness annotation framework is imposed.
- Mutation testing uses PIT over all production classes with the unit suite by default; integration-gated mutation runs are explicit/local, not a CI gate.
