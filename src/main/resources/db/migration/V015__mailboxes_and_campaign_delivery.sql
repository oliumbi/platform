-- Per-message mail account selection for separate SMTP credentials, and a
-- nullable campaign correlation id so Studio can summarize delivery without a
-- separate per-recipient campaign table. Existing rows use the shared mailbox.

ALTER TABLE queue.message
    ADD COLUMN mailbox text NOT NULL DEFAULT 'default',
    ADD COLUMN correlation_id uuid,
    ADD CONSTRAINT queue_message_mailbox_length CHECK (char_length(mailbox) BETWEEN 1 AND 64);

ALTER TABLE messaging.message
    ADD COLUMN mailbox text NOT NULL DEFAULT 'default',
    ADD COLUMN correlation_id uuid,
    ADD CONSTRAINT messaging_message_mailbox_length CHECK (char_length(mailbox) BETWEEN 1 AND 64);

CREATE INDEX messaging_message_correlation_idx
    ON messaging.message (correlation_id, status)
    WHERE correlation_id IS NOT NULL;

ALTER TABLE zelglihof.campaign
    ADD COLUMN recipient_count integer NOT NULL DEFAULT 0,
    ADD CONSTRAINT campaign_recipient_count_nonnegative CHECK (recipient_count >= 0);
