package ch.oliumbi.platform.messaging;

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
        UUID correlationId) {
}
