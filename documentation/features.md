# Platform features

## Implemented (walking skeleton)

- **Jublawoma public events** — `GET /api/v1/public/jublawoma/events?page=0`: running/upcoming events (`ends_on >= today`), ordered by `starts_on`, `id`, 30 per page, `{ items, nextPage }`; public image metadata `{ id, alt }` resolved in batch from `assets.image` (private images hidden).
- **Jublawoma home aggregate** — `GET /api/v1/public/jublawoma/home`: `{ nextEvent, promotions }`; next running/upcoming event and active promotions (`starts_at <= now <= ends_at`, newest first), with public image metadata.
- **Jublawoma members** — `GET /api/v1/public/jublawoma/members`: full roster ordered by name/id with leadership flag and public image metadata.
- **Jublawoma stories** — `GET /api/v1/public/jublawoma/stories?page=0`: published stories with `published_on <= today`, 30 per page, newest first, public image metadata.
- **Identity sessions** — `POST /api/v1/auth/sessions`, `GET /api/v1/auth/session`, `DELETE /api/v1/auth/session`: opaque platform token (SHA-256 hash stored), BCrypt login with timing equalizer, 7-day expiry, role/permission lookup on each validation, idempotent logout/revocation.
- **Shared API foundation** — request ID filter, structured error envelope, validation/unexpected error handler.
- **OpenAPI** — code-first `/v3/api-docs` and Swagger UI `/docs`.
- **Flyway baseline** — V001–V017 applied from zero in integration tests.

## Planned slices

- Assets: image bytes/variants/upload/alt/usage/delete, document URLs and slots.
- Remaining public reads/submissions per site (content, donations, reservations, inquiries, newsletter, campaigns).
- Identity/sessions/roles/audit; Studio/admin APIs; messaging/notifications/templates/outbox; analytics; cleanup jobs.
- OpenAPI checked-in spec + generated web client; contract tests.
