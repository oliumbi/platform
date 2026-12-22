# Platform features

## Implemented

- **Jublawoma public reads** — events, home aggregate, members, stories list/detail/gallery, donations/item availability; public image metadata via assets module.
- **Jublawoma submissions/admin** — idempotent donation commitments with item lock/exact decimal capacity; Studio CRUD for promotions/stories/story-images/events/members/donations/donation-items/commitments.
- **Uncle-T public reads/submissions** — showcases list/detail/gallery, visible reviews; idempotent inquiries with notification/queue email and moderation-hidden review submissions.
- **Uncle-T Studio CRUD** — showcases, showcase-images, reviews moderation, inquiries list/update/delete.
- **Zelglihof public flows** — product/availability/variant reads, promotions, latest articles/detail/gallery, contact inquiry, newsletter signup/confirm/unsubscribe, transactional reservation (row lock, idempotency, honeypot, stock decrement, notifications/emails).
- **Zelglihof Studio CRUD** — `/api/v1/admin/zelglihof/...`: promotions, articles/article-images, products/products-variants with archive/delete rules, product-reservations status/cancel with row-locked stock restoration, inquiries list/status/delete; optimistic updatedAt conflict handling, image-site validation and pagination/search/sort.
- **Zelglihof admin newsletter** — subscriber list/detail/delete/confirm/unsubscribe/correct-email consent chain; campaign draft CRUD, optimistic `updatedAt`, send/test/delivery summary with 500-recipient bound/batching/correlation id.
- **Assets/documents/slots** — image processing/variants/local storage, public image content/meta/document routes, admin upload/detail/content/visibility/alt/usage/delete guard, Jublawoma document slots, restrictive FK deletion mapped to `409 asset.in_use`.
- **Identity** — opaque platform sessions create/validate/revoke; admin account CRUD/password reset/permission grant-revoke; self-service profile/password; BCrypt policy, timing equalizer, session revocation, `studio.admin` authorization.
- **Messaging** — queue intake/claim/lease/retry/attempt state machine, per-mailbox SMTP transports (`default`, `zelglihof-newsletter`), message history/detail/summary API, Prometheus metrics; tests use mocked transport (live SMTP/Mailpit verification pending).
- **Notifications** — recipient resolution from `studio.notification_recipient`, inbox inserts, email queue dispatch, account inbox list/summary/mark-read/mark-all and channel preferences with site-permission scoping.
- **Templates** — platform-owned versioned template resources (`<project>.<domain>.<event>@v<major>`) for reservation, inquiry, newsletter/campaign and donation emails.
- **Analytics/traffic** — anonymous view counter upsert and zero-filled traffic summary (30-day window, top routes, remaining bucket, peak/today/last7/previous) with site-scoped admin access.
- **Audit** — append-only audit record service (failure-swallowing, `REQUIRES_NEW`) and admin list/filter/limit API; audit writes not yet wired into every mutation module.
- **Retention** — platform-owned transactional retention job with advisory lock, configurable windows and optional scheduler (disabled by default).
- **Shared API/OpenAPI** — request-ID filter, structured error envelope, code-first `/v3/api-docs`, Swagger UI `/docs`; Flyway V001–V017 baseline applied from zero in integration tests.

## Remaining slices / gaps

- Wire audit event writes into mutation modules and admin endpoints (audit service/list API exists).
- Campaign HTML/Markdown parity and full email frame parity; live SMTP/Mailpit verification.
- Notification email templates and template preview/abuse-limit workflow.
- OpenAPI checked-in spec + generated TypeScript client + contract tests.
- Web repository extraction and infrastructure local-dev web services.
- Retention role separation: retention needs DELETE privilege on audit_event (migration/owner role, not restricted studio runtime role).
