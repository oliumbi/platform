# Platform features

## Implemented (walking skeleton)

- **Jublawoma public events** — `GET /api/v1/public/jublawoma/events?page=0`: running/upcoming events (`ends_on >= today`), ordered by `starts_on`, `id`, 30 per page, `{ items, nextPage }`; public image metadata `{ id, alt }` resolved in batch from `assets.image` (private images hidden).
- **Jublawoma home aggregate** — `GET /api/v1/public/jublawoma/home`: `{ nextEvent, promotions }`; next running/upcoming event and active promotions (`starts_at <= now <= ends_at`, newest first), with public image metadata.
- **Jublawoma members** — `GET /api/v1/public/jublawoma/members`: full roster ordered by name/id with leadership flag and public image metadata.
- **Jublawoma stories** — `GET /api/v1/public/jublawoma/stories?page=0` and `GET /api/v1/public/jublawoma/stories/{slug}`: published stories with `published_on <= today`, cover/gallery metadata, body/author.
- **Jublawoma donations** — `GET /api/v1/public/jublawoma/donations` and `POST /api/v1/public/jublawoma/donation-commitments`: active donation/item availability with exact decimal arithmetic, locked item, submission-id replay, honeypot, commitment snapshot, notification/queue email.
- **Uncle-T public reads** — `GET /api/v1/public/unclet/showcases?page=0`, `GET /api/v1/public/unclet/showcases/{slug}`, `GET /api/v1/public/unclet/reviews?page=0`: published showcases with excerpt/gallery, visible reviews.
- **Uncle-T public submissions** — `POST /api/v1/public/unclet/inquiries` (honeypot, submission-id replay, notification inbox/email, confirmation queue) and `POST /api/v1/public/unclet/reviews` (moderation-hidden, idempotent).
- **Assets/documents/slots** — public image content/meta/document routes and Jublawoma document slot route; admin image/document upload, detail, content, visibility/alt, usage/delete guard and document slot assignment; image processing/variants/local storage; restrictive FK deletion errors mapped to `409 asset.in_use`.
- **Zelglihof public reservation** — `POST /api/v1/public/zelglihof/reservations`: row-locked variant, availability/window checks, honeypot, submission-id replay, atomic stock decrement, notification inbox/email queue and versioned templates.
- **Queue/templates/notifications foundation** — `queue.message` insertion, `TemplateService` (`<project>.<domain>.<event>@v<major>` resources), notification recipient resolution/preferences/inbox insert.
- **Messaging delivery** — queue intake/claim/lease/retry/attempt state machine, per-mailbox SMTP transports, message history/detail/summary API under `/api/v1/messages`, metrics; integration tests use mocked transport (live SMTP/Mailpit verification still needed locally).
- **Identity sessions/admin** — session create/validate/revoke; admin account CRUD/password/permissions; self-service profile/password; opaque tokens, BCrypt, password policy and session revocation.
- **Shared API foundation** — request ID filter, structured error envelope, validation/unexpected error handler.
- **OpenAPI** — code-first `/v3/api-docs` and Swagger UI `/docs`.
- **Flyway baseline** — V001–V017 applied from zero in integration tests.

## Planned slices

- Assets: image bytes/variants/upload/alt/usage/delete, document URLs and slots.
- Remaining public reads/submissions per site (content, donations, reservations, inquiries, newsletter, campaigns).
- Identity/sessions/roles/audit; Studio/admin APIs; messaging/notifications/templates/outbox; analytics; cleanup jobs.
- OpenAPI checked-in spec + generated web client; contract tests.
