package ch.oliumbi.platform.messaging.api;

import java.util.UUID;

public record EmailMessage(
        String site,
        String sender,
        String recipient,
        String replyTo,
        String subject,
        String text,
        String html,
        String mailbox,
        UUID correlationId,
        String listUnsubscribe) {

    public EmailMessage(String site,
                        String sender,
                        String recipient,
                        String replyTo,
                        String subject,
                        String text,
                        String html,
                        String mailbox,
                        UUID correlationId) {
        this(site, sender, recipient, replyTo, subject, text, html, mailbox, correlationId, null);
    }
}
