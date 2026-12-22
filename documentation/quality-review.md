# Platform self-review

**Review date:** 2026-12-22
**Scope:** `platform` main/test sources after the package-structure review and test additions.
**Baseline command:** `.\mvnw.cmd clean test` with disposable PostgreSQL 18 (`PLATFORM_TEST_JDBC_URL`, `PLATFORM_TEST_DATABASE_USER`, `PLATFORM_TEST_DATABASE_PASSWORD`).

## Verification results

| Check | Result |
| --- | --- |
| Maven test suite | **221 tests, 0 failures, 0 errors, 0 skipped** |
| Checkstyle | **0 violations** |
| Spring Modulith verification | **passed** |
| Flyway baseline | V001–V017 applied from zero on PostgreSQL 18 |
| JaCoCo line coverage | **90.6%** (5275 / 5823 lines) |
| JaCoCo branch coverage | **70.1%** (1257 / 1792 branches) |
| OpenAPI | checked in at `openapi/openapi-v1.json`; web client generated from it |

JaCoCo report: `target/site/jacoco/index.html` after `mvn test`.

## Folder structure

Before this review, most modules were flat packages (for example 73 files directly in
`zelglihof`, 58 in `assets`, 34 in `identity`). That made ownership, navigation and
review hard. The structure now uses:

- **Platform-level modules** (`identity`, `assets`, `messaging`, `notifications`,
  `analytics`, `studio`, `maintenance`): layered subpackages — `api`, `web`, `data`,
  `service`/`domain`/`security`, feature packages (`image`, `storage`, `retention`,
  `delivery`, `processing`, `intake`, `metrics`) and `config`.
- **Site modules** (`jublawoma`, `unclet`, `zelglihof`): feature packages such as
  `events`, `stories`, `donations`, `showcases`, `products`, `reservations`,
  `newsletter/subscriber`, `newsletter/campaign`, plus shared `admin`/`web`/`service`
  packages where the feature is cross-cutting.
- **Cross-module boundary:** only named-interface `api` packages are imported across
  modules (`identity.api`, `assets.api`, `messaging.api`, `notifications.api`,
  `shared.web`). Internal data/repository packages are no longer reached from other
  modules.

Examples of improved encapsulation from the review:

- Site admin services no longer depend on `assets`' internal `ImageService`; they call
  `assets.api.AssetsService.requireImage(...)`.
- Notifications no longer reads `identity`'s `AccountPermissionRepository`; it calls
  `identity.api.AccountService.permissionNames(...)`.
- Public module APIs live in `*.api` packages with `@NamedInterface("api")`.

## Testability

**Strengths**

- HTTP/integration tests use MockMvc against a real PostgreSQL 18 database, applying
  Flyway migrations from zero; auth, validation, conflicts, idempotency, stock/donation
  locking and side-effect records are exercised through the public API.
- Pure domain/policy logic is unit-tested where it is naturally isolated: delivery state
  machine, image processing/orientation/size, blob storage/path safety/orphan cleanup,
  retention properties, messaging data models, audit failure swallowing.
- Side-effect tests assert persisted notifications, queue rows, message history and
  audit rows; email transport is mocked at the mail-sender boundary.
- JaCoCo is wired into `test`, so every run produces an inspectable coverage report.
- Added in this review: `LocalBlobStorageTest` (upload/publish/read/delete, oversize,
  empty, duplicate active upload, orphan cleanup preserving known/active uploads) and
  retention property round-trip coverage.

**Weak spots (still below average)**

- `jublawoma.donations.DonationAdminService` (48.3% line): create/delete are covered via
  integration flow, but update/stale-token/search/sort and validation branches are thin.
- Admin support helpers (`UncletAdminSupport` 70.4%, `JublawomaAdminSupport` 75%,
  `ZelglihofAdminSupport` 79.5%) contain many validation branches exercised indirectly.
- `identity.data` (68.4% line) is mostly JPA getters/setters covered through integration
  flows rather than direct unit tests; acceptable but visible in the metric.
- Branch coverage is 70.1%, below line coverage; null/optional/error branches are the
  main gap.

## Code quality and SOLID review

| Principle | Assessment |
| --- | --- |
| Single responsibility | Good separation between controllers (HTTP/validation/audit recording), services (use cases/transactions), repositories/read models (persistence) and storage/image helpers. Large site modules are split by feature. Controllers still carry audit-call orchestration, which is deliberate (audit after mutation success). |
| Open/closed | No excessive abstraction layers; site-specific rules stay in site modules. New sites/features add modules/packages rather than branching shared code. Template rendering is key/version based (`<project>.<domain>.<event>@vN`). |
| Liskov substitution | No meaningful inheritance hierarchies; exceptions (`ApiException`) are simple and consistent. |
| Interface segregation | Improved in this review: cross-module consumers use narrow public services/DTOs in `*.api`; internal repositories and image-processing internals are no longer exposed. |
| Dependency inversion | Services depend on Spring Data repositories/JdbcTemplate directly rather than custom ports. This is a pragmatic trade-off for a low-traffic monolith; integration tests cover persistence behavior. Introducing ports for every repository would add ceremony without clear benefit. |
| Duplication | Known debt: `JublawomaAdminSupport`, `UncletAdminSupport` and `ZelglihofAdminSupport` duplicate pagination/validation/sort helpers. They differ slightly per site; a shared support module is a candidate only if the differences converge. |
| Error handling | Structured `{ error: { code, message, requestId, fields, details } }` envelope; English developer messages; web translates codes. Audit failures are swallowed in `REQUIRES_NEW` so audit cannot fail a mutation. |
| Data integrity | Row locks, unique submission ids, exact decimal arithmetic, restrictive asset references and transactional side effects are covered by integration tests. |

## Other observations / risks

- **Site module size:** `zelglihof` still has ~73 classes, though now in nine focused
  packages; `newsletter` is split into subscriber and campaign subpackages. Further
  decomposition should follow real change pressure, not file count alone.
- **Test isolation:** integration tests clean shared tables in `@BeforeEach`/`@AfterEach`
  and run sequentially via Surefire defaults; parallelizing them later requires
  per-test schema/data isolation.
- **OpenAPI:** checked in and mirrored in web; schema-name collisions were resolved with
  explicit `@Schema(name = ...)`. Regenerate after any DTO/endpoint change.
- **Remaining functional gaps:** template registry/preview/abuse limits, notification
  email templates, full campaign HTML/Markdown parity, live SMTP/Mailpit delivery
  verification, retention role separation (DELETE on audit via owner/migration role),
  browser E2E automation against the live platform, and production infrastructure
  extraction. These are recorded in `features.md` and `assumptions.md`.

## Recommended baseline for future changes

- Run `.\mvnw.cmd clean test` with PostgreSQL env set; require 0 Checkstyle violations,
  Modulith verification and no skipped integration suites.
- Keep overall line coverage at or above the current ~90% baseline; add tests for
  behavior changes, especially validation/conflict branches.
- Preserve module boundaries: no new flat packages directly under a module; cross-module
  imports only through `*.api` named interfaces.
- Add a focused test when touching `DonationAdminService` or admin support helpers to
  reduce the remaining low-coverage areas.
