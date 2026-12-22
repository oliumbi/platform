-- A subscriber email can carry List-Unsubscribe / List-Unsubscribe-Post, so a
-- mail client can offer one-click unsubscription. Transactional mail leaves the
-- column null. Additive and nullable; safe to apply before the application.
ALTER TABLE queue.message
    ADD COLUMN list_unsubscribe text;

ALTER TABLE messaging.message
    ADD COLUMN list_unsubscribe text;
