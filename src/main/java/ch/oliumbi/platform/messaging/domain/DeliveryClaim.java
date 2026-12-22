package ch.oliumbi.platform.messaging.domain;

import java.util.UUID;

public record DeliveryClaim(
        UUID messageId,
        int attempt,
        String site,
        String type,
        String sender,
        String recipient,
        String replyTo,
        String subject,
        String text,
        String html,
        String listUnsubscribe,
        String mailbox,
        UUID correlationId) {

    public DeliveryClaim(
            UUID messageId,
            int attempt,
            String site,
            String type,
            String sender,
            String recipient,
            String replyTo,
            String subject,
            String text,
            String html,
            String listUnsubscribe) {
        this(
                messageId,
                attempt,
                site,
                type,
                sender,
                recipient,
                replyTo,
                subject,
                text,
                html,
                listUnsubscribe,
                "default",
                null);
    }

    public DeliveryClaim(
            UUID messageId,
            int attempt,
            String site,
            String type,
            String sender,
            String recipient,
            String replyTo,
            String subject,
            String text,
            String html) {
        this(messageId, attempt, site, type, sender, recipient, replyTo, subject, text, html, null, "default", null);
    }
}
