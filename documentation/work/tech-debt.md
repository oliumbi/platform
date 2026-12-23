# Tech debt and accepted trade-offs

Structural debt and accepted trade-offs for `platform`.

| ID | Area | Severity | Next action |
| --- | --- | --- | --- |
| PTD-01 | Cross-schema SQL | Medium | Cross-module SQL is declared in `ModuleTableOwnershipTest` allowlist (`AssetUsageService`, `RetentionCleanupRepository`, `NotificationsService`, `CampaignRepository`); promote these to explicit read-model/contract APIs when the schema cleanup project starts. |
| PTD-02 | Legacy DB roles/RLS | Medium | Single platform database user is accepted; V001/V013 NOLOGIN roles and RLS policies remain in the frozen baseline. Remove or repurpose them only in the later schema-cleanup project with a recorded migration plan; review the security model in open-work before cutover. |
| PTD-03 | Web/platform validation duplication | Low | Content/form validation exists in web Zod and platform Java for UX parity; keep platform authoritative and add the parity regression check tracked in `open-work.md`. |
| PTD-04 | Mutation testing integration gap | Low | Default PIT run excludes `*IntegrationTest` (fast unit mutation baseline); integration-gated classes are sampled explicitly. Consider a periodic full integration mutation run for critical flows. |
| PTD-05 | Web test structural guards | Low | Some web tests still scan source text for wiring/auth/CSRF guards; pair them with behavioural/RPC round-trip tests where feasible (Seroval error boundary test already added). |
| PTD-06 | Database schema roles/cleanup | Low | Schema is frozen at V001–V017 through the split; role/RLS cleanup, baseline consolidation and schema redesign are deferred to the post-cutover schema project. |
| PTD-07 | Runtime and migration share one database user | High | Owner review pending before cutover: runtime has full cross-schema DML and future migrations need ownership/superuser; at minimum separate migrator/DDL from runtime and keep monitoring read-only. See `open-work.md`. |
| PTD-08 | Cross-repo links and contract copy | Medium | Decision/ADR references point to `../apps/assessment/...`, and the OpenAPI spec is copied manually to `../web`; move canonical decisions to stable homes and add a cross-repo contract check. |
| PTD-09 | Repository hygiene and license | Medium | `target-unclet-test-compile.log` is tracked at root; remove it (LICENSE added under the portfolio MIT-code policy). |
