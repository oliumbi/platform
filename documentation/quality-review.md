# Platform self-review

**Review date:** 2026-12-30 (updated after 2026-12-30 split-parity audit fixes)
**Scope:** `platform` main/test sources.
**Baseline command:** `.\mvnw.cmd clean test` with disposable PostgreSQL 18 (`PLATFORM_TEST_JDBC_URL`, `PLATFORM_TEST_DATABASE_USER`, `PLATFORM_TEST_DATABASE_PASSWORD`).

## Verification results

| Check | Result |
| --- | --- |
| Maven test suite | **388 tests, 0 failures, 0 errors, 0 skipped** (with PostgreSQL 18 env; parity-audit regression tests and real concurrent session race tests included) |
| Spotless (Palantir Java Format) | **clean** (470 Java files) |
| Checkstyle | **0 violations** |
| PMD (low-noise default ruleset) | **0 violations** |
| Spring Modulith verification | **passed** |
| Module table ownership fitness | **passed** (`ModuleTableOwnershipTest`) |
| OpenAPI drift gate | **passed** (`OpenApiContractIntegrationTest`) |
| Flyway baseline | V001–V017 applied from zero on PostgreSQL 18; one-shot `--migrate` applies then no-ops idempotently |
| JaCoCo line coverage | **94.7%** (6835 / 7218 lines) |
| JaCoCo branch coverage | **78.5%** (1548 / 1972 branches) |
| OpenAPI | checked in at `openapi/openapi-v1.json`; web client regenerated from it |

JaCoCo report: `target/site/jacoco/index.html` after `mvn test`.

## Folder structure and naming

- **Studio naming is consistent:** authenticated administration endpoints live under
  `/api/v1/studio/...`; controllers are `*StudioController` in their domain feature
  package (e.g. `jublawoma.events.EventStudioController`,
  `zelglihof.products.ProductStudioController`,
  `zelglihof.newsletter.subscriber.SubscriberStudioController`). Public controllers
  are `*Controller` in the same feature package (`EventsController`,
  `ShowcasesController`, `ProductsController`, `PublicImageController`, ...).
- **Monolithic admin controllers were split** into domain controllers (Jublawoma,
  Uncle-T, Zelglihof, assets, analytics); no controller is a 300–450-line catch-all.
- **Platform modules** (`identity`, `assets`, `messaging`, `notifications`,
  `analytics`, `studio`, `maintenance`): layered `api`/`web`/`data`/`service` plus
  feature packages (`image`, `storage`, `retention`, `delivery`, `processing`,
  `intake`, `metrics`) and `config`.
- **Site modules** (`jublawoma`, `unclet`, `zelglihof`): feature packages such as
  `events`, `stories`, `donations`, `showcases`, `products`, `reservations`,
  `newsletter/subscriber`, `newsletter/campaign`.
- **Cross-module boundary:** only named-interface packages are imported across
  modules (`identity.api`, `assets.api`, `messaging.api`, `notifications.api`,
  `shared.web`, `shared.studio`). Modulith checks Java imports only;
  `ModuleTableOwnershipTest` restricts cross-schema SQL to the declared
  `AssetUsageService`, `DocumentSlotRepository`, `RetentionCleanupRepository`,
  `NotificationsService`, `AccountNotificationRepository` and `CampaignRepository`
  read-model/retention allowlist.
- **Duplication reduced:** `JublawomaAdminSupport`, `UncletAdminSupport` and
  `ZelglihofAdminSupport` were replaced by one `shared.studio.StudioSupport` with
  unit-tested paging/parsing/validation/link/integrity helpers. Site-specific
  authorization helpers/interceptors were replaced by
  `identity.api.IdentityAuthorization.requireManager(authorization, site)`.
- **Test packages now mirror source packages** (no test-only leaf packages; multi-domain
  admin integration tests were split by domain). Empty `api`/`admin`/`web` directories
  were removed.

## Persistence: JPA vs raw SQL

Standard Studio CRUD/list/get/create/update/delete now uses Spring Data JPA/Hibernate
entities and repositories with pessimistic locks and optimistic `updatedAt` checks
(Jublawoma events/members/promotions/stories/story-images/donations/donation-items/
commitments; Uncle-T showcases/showcase-images/reviews/inquiries; Zelglihof products/
variants/articles/article-images/promotions/inquiries/reservations). Account
notification preferences and audit rows also use JPA.

`JdbcTemplate` remains only for documented special cases:

- aggregate/public read models (`AnalyticsService`, `PublicReadRepository`,
  `AssetUsageService`, `DonationsService` active-window availability),
- transactional public submission flows with `ON CONFLICT` idempotency and row locks
  (`DonationCommitmentService`, `UncletSubmissionService`, `InquiryService`,
  `ReservationService`),
- newsletter campaign/subscriber locking, consent upserts and delivery summaries
  (`CampaignRepository`, `SubscriberRepository`),
- bulk retention cleanup across modules (`RetentionCleanupRepository`),
- notification recipient resolution across the `studio.notification_recipient` view
  (`NotificationsService`).

## Testability

**Strengths**

- HTTP/integration tests use MockMvc against real PostgreSQL 18 with Flyway from zero,
  covering auth, validation, conflicts, optimistic locks, idempotency, stock/donation
  capacity, audit rows and notification/queue side effects.
- Pure logic has unit tests: `StudioSupportTest`, `IdentityAuthorizationTest`,
  `NotificationAccessTest`, `NotificationPreferencesServiceTest`, `AnalyticsServiceTest`,
  `RetentionServiceTest`, `AuditServiceTest`, `LocalBlobStorageTest`, image
  processing/orientation/size tests, delivery state machine, extracted Studio service
  validation/mapping helpers per module, `PublicReadServiceTest`,
  `ProductReservationStudioServiceTest`, `InquiryEmailsTest`, `NewsletterTokensTest`.
- JaCoCo runs with `mvn test`, so coverage is visible on every run.
- Extracted long methods into named helpers and tested the pure branches directly.
- Added focused tests from mutation survivors and review gaps: `RequestIdFilterTest`,
  `ProductEntityTest`, dimension-limit rejection, bounded orphan-cleanup resume/fresh
  directory behavior, entity-to-response mapping assertions and parsing/link boundaries.
- Counter-review fixes: structural `ApiExceptionHandler` mappings for malformed
  requests/validation/type mismatch/unknown sort/framework 404/405/406/415/oversized
  uploads plus integrity/concurrency/transient/missing-part handlers; one-shot
  `--migrate` command with startup Flyway disabled by default and deterministic
  apply-then-no-op test; retention enabled by default with hourly expired-session
  purge; Pageable max size 100; validated notification preference request; Unclet
  mail config through Spring properties; springdoc dev-profile only; OpenAPI drift
  gate; module table ownership fitness test.
- Split-parity audit fixes (2026-12-30, session race tests 2026-12-31): stable
  ISO timestamp formatting and API header filter; session `@DynamicUpdate` and
  login pessimistic lock with real concurrent transaction tests (stale update
  after revoke and blocking row lock); Flyway connection retries for the
  one-shot boot-order migrator; bearer token bounds/case-insensitive scheme;
  self-protection guards; trusted per-client rate
  limiting; hidden slot `410`; site-scoped asset usage; campaign locking/status/
  delivery and Markdown plain-text parity; atomic notification upsert/404/trim/
  throttled logs; legacy request validation and strict unknown fields; database
  clock and showcase excerpt/gallery filtering; negative page `400`; document-slot
  enum/upsert; article-image tie-breaker; message worker immediate start.
- PIT mutation testing runs locally/periodically over all production classes against the
  fast unit suite; integration-gated classes are sampled with targeted integration runs
  when needed.

**Weak spots (still below average)**

- `JpegInspector` (76% line / 62.5% branch) and `TemplateService` (76.2% / 62.5%)
  have untested error branches.
- `AccountNotificationsController` (78.8% line / 37.5% branch) and
  `NotificationsService` (81.1% line) are mostly exercised through integration tests;
  some null/forbidden branches remain.
- Storage edge cases in `LocalBlobStorage`, `StorageFiles` and `OrphanCleanup` cover main
  flows and bounded cleanup, but not link/permission failure paths.
- Branch coverage is 78.5% vs 94.7% line coverage; remaining gaps are mostly defensive
  error branches. Mutation survivors concentrate in integration-gated classes not run by
  the fast unit suite, JPA entity getter/mapping boilerplate and image-encoder quality
  retry branches.

## Code quality and SOLID review

| Principle | Assessment |
| --- | --- |
| Single responsibility | Controllers handle HTTP validation/auth/audit orchestration; services own use cases/transactions; JPA repositories/entities own persistence; special SQL read models are isolated and documented. Studio controllers are now split per domain. |
| Open/closed | Site-specific rules stay in site modules; new sites/features add modules/packages. Template keys are versioned (`<project>.<domain>.<event>@vN`). |
| Liskov substitution | No meaningful inheritance hierarchies; `ApiException` is consistent. |
| Interface segregation | Cross-module consumers use narrow `*.api` services/DTOs; internal repositories and image processing are hidden. Shared Studio helpers are one focused package. |
| Dependency inversion | Services depend on Spring Data repositories/JdbcTemplate directly rather than custom ports. Pragmatic for a low-traffic monolith; integration tests cover persistence behavior. |
| Duplication | Admin support duplication removed. Remaining duplication is limited to per-site feature/test setup patterns and similar CRUD controllers, which follow a consistent template. |
| Error handling | Structured `{ error: { code, message, requestId, fields, details } }` envelope; English developer messages; web translates codes. Audit failures are swallowed in `REQUIRES_NEW` so audit cannot fail a mutation. |
| Data integrity | Row locks, unique submission ids, exact decimal arithmetic, restrictive asset references and transactional side effects are covered by integration tests. |

## Other observations / risks

- Site modules remain moderately large in class count (`zelglihof` ~90 classes, split
  across nine focused packages), but feature packages are coherent and navigable.
- A few controllers still carry audit calls per mutation; this is deliberate
  (audit after successful mutation) and keeps services free of actor/session concerns.
- `StudioSupport` is now 360 lines but contains only static, individually unit-tested
  pure helpers; splitting it further by concern (paging/parsing/integrity) is optional.
- **Remaining functional gaps:** accepted post-cutover debt is the template
  registry/preview/abuse limits, notification email templates, audit labels and
  full field-error mapping; production infrastructure, local browser smoke and
  live Mailpit worker delivery are implemented in `../infrastructure`; the
  test-server rehearsal, real-provider SMTP delivery and the same-host
  production cutover (2027-01-01) passed, with owner end-user acceptance and
  post-test backup verification complete. Remaining are the production-domain
  DNS-01 renewal smoke check and stabilization cleanup (see
  `../infrastructure/documentation/runbooks/restore.md` and `cutover.md`).
  Recorded in `features.md`, `assumptions.md` and `work/open-work.md`.

## Low-noise static analysis and mutation testing

The project intentionally avoids a large annotation-heavy analysis stack:

- **Formatting:** Spotless with Palantir Java Format 2.102 (120-column width, four-space
  indent, close to IntelliJ's default layout) runs as a `validate` check; apply with
  `.\mvnw.cmd spotless:apply`. No manual formatting conventions beyond this.
- **Checkstyle:** existing low-churn ruleset (tabs/trailing whitespace/imports/braces)
  stays in `validate`.
- **PMD:** Maven PMD 7.17 default ruleset minus `UnusedPrivateMethod` (JPA lifecycle
  callbacks are invoked reflectively). Current result: **0 violations** with no
  suppression annotations.
- **SpotBugs:** evaluated ad hoc (134 findings, 0 high; mostly `EI_EXPOSE_REP*` on Spring
  DI fields and DTO collections plus JPA callback false positives). Not wired into the
  build because the noise would outweigh value; its actionable findings were fixed
  instead (request-ID allowlist in `RequestIdFilter`, null guards in `FileInspection`/
  `LocalBlobStorage`, debug log for idempotent permission grants).
- **Nullness/Error Prone/Sonar:** not adopted; the codebase has no nullness annotations
  and adding them everywhere would hurt development for limited value in a small
  Spring Boot service. JSpecify/NullAway can be revisited if a module grows.
- **Mutation testing:** PIT 1.31.1 with JUnit 5 plugin mutates all `ch.oliumbi.platform.*`
  classes. Default `mvn org.pitest:pitest-maven:mutationCoverage` uses unit tests and
  excludes `*IntegrationTest` for a ~2 minute run; report at `target/pit-reports`.
  Mutation testing is a periodic/local review tool, not a CI gate. Current unit-only
  baseline (2026-12-22): 2,572 mutations, 944 detected (943 killed + 1 timed out),
  107 survived, 1,521 no coverage; test strength 89.8% on covered mutations. The run
  leaves integration-gated classes (newsletter, donations, reservations, identity
  services, repositories, controllers) with no coverage; a targeted integration run on
  `CampaignService` (58 mutations, 41 killed = 71%) showed the integration suites do
  exercise those paths but are much slower. Survivors are mostly JPA entity getters,
  defensive file/image cleanup branches and untested service validation boundaries.

## Recommended baseline for future changes

- Run `.\mvnw.cmd clean test` with PostgreSQL env set; require Spotless/Checkstyle/PMD
  clean, Modulith verification and no skipped integration suites.
- Keep line coverage at or above the current ~95% baseline and branch coverage at or
  above the current ~79% baseline; add tests for changed branches.
- Use `.\mvnw.cmd spotless:apply` before committing; do not add blanket suppressions or
  nullness annotations.
- Run mutation testing periodically (or for high-risk changes) with
  `.\mvnw.cmd org.pitest:pitest-maven:mutationCoverage`; use targeted integration runs
  for integration-gated classes.
- Preserve module boundaries and naming: `*StudioController` + `/api/v1/studio/...`,
  public `*Controller` + `/api/v1/public/...`, cross-module imports only through
  named-interface packages, JPA for standard CRUD and documented SQL only for special
  queries.
