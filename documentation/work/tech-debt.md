# Tech debt and accepted trade-offs

Structural debt and accepted trade-offs for `platform`.

| ID | Area | Severity | Next action |
| --- | --- | --- | --- |
| PTD-01 | Cross-schema SQL | Medium | Cross-module SQL is declared in `ModuleTableOwnershipTest` allowlist (`AssetUsageService`, `DocumentSlotRepository`, `RetentionCleanupRepository`, `NotificationsService`, `AccountNotificationRepository`, `CampaignRepository`); promote these to explicit read-model/contract APIs when the schema cleanup project starts. |
| PTD-02 | Legacy DB roles/RLS | Medium | Split runtime/migrator roles are decided (2026-12-23); runtime is DML-only, migrator owns DDL. V001/V013 NOLOGIN site roles and RLS policies remain in the frozen baseline until the later schema-cleanup project retires them with a recorded migration plan. |
| PTD-03 | Web/platform validation duplication | Low | Content/form validation exists in web Zod and platform Java for UX parity; keep platform authoritative and add the parity regression check tracked in `open-work.md`. |
| PTD-04 | Mutation testing integration gap | Low | Default PIT run excludes `*IntegrationTest` (fast unit mutation baseline); integration-gated classes are sampled explicitly. Consider a periodic full integration mutation run for critical flows. |
| PTD-05 | Web test structural guards | Low | Some web tests still scan source text for wiring/auth/CSRF guards; pair them with behavioural/RPC round-trip tests where feasible (Seroval error boundary test already added). |
| PTD-06 | Database schema roles/cleanup | Low | Schema is frozen at V001–V017 through the split; role/RLS cleanup, baseline consolidation and schema redesign are deferred to the post-cutover schema project. |
| PTD-07 | Production role provisioning parity | Medium | Local compose now provisions migrator + runtime roles (`platform-roles`) and verifies runtime DDL denial; production extraction must provision the same two roles (separate migrator/DDL owner and runtime DML-only with `studio` membership) and verify on a production copy. |
| PTD-08 | Cross-repo links and contract copy | Medium | Decision/ADR references point to `../apps/assessment/...`, and the OpenAPI spec is copied manually to `../web`; move canonical decisions to stable homes and add a cross-repo contract check. |
