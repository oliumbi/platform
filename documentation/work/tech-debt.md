# Tech debt and accepted trade-offs

Structural debt and accepted trade-offs for `platform`.

| ID | Area | Severity | Next action |
| --- | --- | --- | --- |
| PTD-01 | Cross-schema SQL | Medium | Cross-module SQL is declared in `ModuleTableOwnershipTest` allowlist (`AssetUsageService`, `DocumentSlotRepository`, `RetentionCleanupRepository`, `NotificationsService`, `AccountNotificationRepository`, `CampaignRepository`); promote these to explicit read-model/contract APIs when the schema cleanup project starts. |
| PTD-02 | Legacy DB roles/RLS | Medium | Split runtime/migrator roles are decided (2026-12-23); runtime is DML-only, migrator owns DDL. V001/V013 NOLOGIN site roles and RLS policies remain in the frozen baseline until the later schema-cleanup project retires them with a recorded migration plan. |
| PTD-03 | Web/platform validation duplication | Low | Content/form validation exists in web Zod and platform Java for UX parity; keep platform authoritative and add the parity regression check tracked in `open-work.md`. |
| PTD-04 | Mutation testing integration gap | Low | Default PIT run excludes `*IntegrationTest` (fast unit mutation baseline); integration-gated classes are sampled explicitly. Consider a periodic full integration mutation run for critical flows. |
| PTD-05 | Web test structural guards | Low | Some web tests still scan source text for wiring/auth/CSRF guards; pair them with behavioural/RPC round-trip tests where feasible (Seroval error boundary test already added). |
| PTD-06 | Database schema roles/cleanup | Low | Schema remains at the V001–V017 baseline after the 2027-01-01 production cutover; role/RLS cleanup, baseline consolidation and schema redesign are deferred to the post-stabilization schema project. |
| PTD-07 | Production role provisioning parity | Medium | Resolved 2027-01-01: local compose (`platform-roles`) and production Ansible provision the migrator/DDL + runtime DML-only roles; runtime DDL denial, append-only audit and monitoring login were verified on the test server, restored production backup and production cutover. |
| PTD-08 | Cross-repo links and contract copy | Medium | Decision/ADR references still point to `../apps/assessment/...`; OpenAPI copy parity, generated-client freshness and structural compatibility checks run in `infrastructure` workspace checks. Remaining: move canonical decisions to stable homes before `apps` is archived. |
