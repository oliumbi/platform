# Platform features

## Implemented

- **Jublawoma public reads** — events, home aggregate, members, stories list/detail/gallery, donations/item availability; public image metadata via assets module.
- **Jublawoma submissions / Studio CRUD** — idempotent donation commitments with item lock/exact decimal capacity; Studio CRUD for promotions/stories/story-images/events/members/donations/donation-items/commitments.
- **Uncle-T public reads/submissions** — showcases list/detail/gallery, visible reviews; idempotent inquiries with notification/queue email and moderation-hidden review submissions.
- **Uncle-T Studio CRUD** — showcases, showcase-images, reviews moderation, inquiries list/update/delete.
- **Zelglihof public flows** — product/availability/variant reads, promotions, latest articles/detail/gallery, contact inquiry, newsletter signup/confirm/unsubscribe, transactional reservation (row lock, idempotency, honeypot, stock decrement, notifications/emails).
- **Zelglihof Studio CRUD** — `/api/v1/studio/zelglihof/...`: promotions, articles/article-images, products/products-variants with archive/delete rules, product-reservations status/cancel with row-locked stock restoration, inquiries list/status/delete; optimistic updatedAt conflict handling, image-site validation and pagination/search/sort.
- **Zelglihof Studio newsletter** — subscriber list/detail/delete/confirm/unsubscribe/correct-email consent chain; campaign draft CRUD, optimistic `updatedAt`, send/test/delivery summary with 500-recipient bound/batching/correlation id.
- **Assets/documents/slots** — image processing/variants/local storage, public image content/meta/document routes, Studio upload/detail/content/visibility/alt/usage/delete guard, Jublawoma document slots, restrictive FK deletion mapped to `409 asset.in_use`.
- **Identity** — opaque platform sessions create/validate/revoke; Studio account CRUD/password reset/permission grant-revoke; self-service profile/password; BCrypt policy, timing equalizer, session revocation, `studio.admin` authorization.
- **Messaging** — queue intake/claim/lease/retry/attempt state machine, per-mailbox SMTP transports (`default`, `zelglihof-newsletter`), message history/detail/summary API, Prometheus metrics; tests use mocked transport (live SMTP/Mailpit verification pending).
- **Notifications** — recipient resolution from `studio.notification_recipient`, inbox inserts, email queue dispatch, account inbox list/summary/mark-read/mark-all and channel preferences with site-permission scoping.
- **Templates** — platform-owned versioned template resources (`<project>.<domain>.<event>@v<major>`) for reservation, inquiry, newsletter/campaign and donation emails.
- **Analytics/traffic** — anonymous view counter upsert and zero-filled traffic summary (30-day window, top routes, remaining bucket, peak/today/last7/previous) with site-scoped Studio access.
- **Audit** - append-only audit record service (failure-swallowing, `REQUIRES_NEW`) and Studio list/filter/limit API. Successful Studio mutations write audit rows after commit: identity account CRUD/password and permission grant/revoke; asset upload/visibility/alt/delete and document-slot assign/clear; Jublawoma, Uncle-T and Zelglihof content CRUD; Zelglihof inquiry/reservation status and cancel/delete, campaign CRUD/send/test and subscriber request-confirmation/delete/unsubscribe/correct-email. Action/entity/summary strings follow the Studio TS audit calls where present (`account.*`, `permission.*`, `asset.visibility`, `asset.delete`, `document_slot.assign`, `review.update`, `inquiry.update`, `reservation.update`, `reservation.cancel`, `product-variant.archive`, `product.archive`, `campaign.send`, `campaign.test`, `subscriber.unsubscribe`, `subscriber.correct-email`). Reads, public/anonymous submissions and failed mutations write no audit row.
- **Retention** — platform-owned transactional retention job with advisory lock, configurable windows and scheduler enabled by default (`PLATFORM_RETENTION_ENABLED` opt-out); includes expired-session purge (expiresAt + 30 days).
- **Shared Studio support** - shared.studio.StudioSupport paging/sort/parsing/validation helpers and ArchiveRequest; IdentityAuthorization.requireManager site/Studio authorization.
- **Shared API/OpenAPI** — request-ID filter, structured error envelope, code-first `/v3/api-docs`, Swagger UI `/docs` (dev profile only); Flyway V001–V017 baseline applied from zero in integration tests; one-shot `--migrate` command.

## Remaining slices / gaps

- Audit web labels/translations for newly added generic actions (`*.create/update/delete`, `asset.upload`, `asset.alt`, `document_slot.clear`, `subscriber.delete`, `subscriber.request-confirmation`); self-service profile/password and auth/session lifecycle remain unaudited (matching the Studio TS calls).
- Campaign HTML/Markdown parity and full email frame parity; live SMTP/Mailpit verification.
- Notification email templates and template preview/abuse-limit workflow.
- Contract/parity E2E and browser verification are still manual/local; `web` consumes the checked-in OpenAPI spec with generated types and local runtime validators.
- Split database roles: migrator/DDL (`PLATFORM_MIGRATION_DATABASE_USER`, one-shot `--migrate` only) and runtime DML-only (`PLATFORM_DATABASE_USER`, no DDL, `studio` membership). Legacy NOLOGIN site roles/RLS remain frozen until schema cleanup retires them; runtime isolation is application-enforced/tests. Retention uses runtime DML grants (DELETE).
- Actuator exposure defaults to health only; Prometheus is opt-in via `MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE=health,prometheus` for the private monitoring network only.
- Rate limiting — app-level `RateLimitFilter` for `POST /api/v1/auth/sessions` (10/min) and non-read `/api/v1/public/**` writes (60/min) per client key; `429 rate.limited` envelope + `Retry-After`; configurable via `PLATFORM_RATE_LIMIT_*`; trusted forwarded headers opt-in only. Edge/Caddy per-client browser limits remain deployment work.
