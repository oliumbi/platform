package ch.oliumbi.platform.messaging.delivery;

import ch.oliumbi.platform.messaging.data.MessageCreateRequest;
import ch.oliumbi.platform.messaging.domain.DeliveryClaim;
import ch.oliumbi.platform.messaging.domain.DeliveryResult;
import ch.oliumbi.platform.messaging.domain.FailureDetail;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class EmailDelivery {

    private static final Logger log = LoggerFactory.getLogger(EmailDelivery.class);

    private final MailboxSenders mailboxes;
    private final Validator validator;

    public EmailDelivery(MailboxSenders mailboxes, Validator validator) {
        this.mailboxes = mailboxes;
        this.validator = validator;
    }

    public DeliveryResult send(DeliveryClaim claim) {
        var rejection = validate(claim);
        if (rejection.isPresent()) {
            return rejection.get();
        }
        var sender = mailboxes.find(claim.mailbox());
        if (sender.isEmpty()) {
            return rejected("INVALID_MAILBOX", "Unknown mailbox: " + claim.mailbox());
        }
        if (!sender.get().sender().equals(claim.sender().trim().toLowerCase(Locale.ROOT))) {
            return rejected("INVALID_SENDER", "The sender does not match the selected mailbox.");
        }
        try {
            sender.get().mailSender().send(prepare(claim));
            return new DeliveryResult.Sent();
        } catch (Exception exception) {
            log.error("Delivery of message {} failed", claim.messageId(), exception);
            return failure(exception);
        }
    }

    private Optional<DeliveryResult.Rejected> validate(DeliveryClaim claim) {
        var violations = validator.validate(MessageCreateRequest.fromClaim(claim));
        if (violations.isEmpty()) {
            return Optional.empty();
        }
        var fields = violations.stream()
                .map(violation -> violation.getPropertyPath().toString())
                .distinct()
                .sorted()
                .collect(Collectors.joining(", "));
        return Optional.of(rejected("INVALID_REQUEST", "Invalid fields: " + fields));
    }

    private MimeMessage prepare(DeliveryClaim claim) throws MessagingException {
        var sender = mailboxes.find(claim.mailbox()).orElseThrow();
        var message = sender.mailSender().createMimeMessage();
        var helper = new MimeMessageHelper(message, true, "UTF-8");
        helper.setFrom(claim.sender());
        helper.setTo(claim.recipient());
        if (claim.replyTo() != null && !claim.replyTo().isBlank()) {
            helper.setReplyTo(claim.replyTo());
        }
        helper.setSubject(claim.subject());
        if (claim.html() == null || claim.html().isBlank()) {
            helper.setText(claim.text());
        } else {
            helper.setText(claim.text(), claim.html());
        }
        // RFC 2369 / RFC 8058: a subscriber mail names the unsubscribe URL and
        // offers the one-click POST the public site already implements.
        if (claim.listUnsubscribe() != null && !claim.listUnsubscribe().isBlank()) {
            message.setHeader("List-Unsubscribe", "<" + claim.listUnsubscribe() + ">");
            message.setHeader("List-Unsubscribe-Post", "List-Unsubscribe=One-Click");
        }
        return message;
    }

    private DeliveryResult failure(Exception exception) {
        return switch (exception) {
            // Authentication problems are operational (rotated credentials, transient outage),
            // not content defects, so the retry budget bounds them instead of failing on sight.
            case MailAuthenticationException ignored ->
                    new DeliveryResult.RetryableFailure(new FailureDetail(
                            "SMTP_AUTHENTICATION_FAILED", "The SMTP server rejected the configured credentials."));
            // JavaMailSenderImpl only throws an empty failed-message map when transport.close()
            // fails after SMTP accepted the message; retrying would duplicate the email.
            case MailSendException sendException when sendException.getFailedMessages().isEmpty() ->
                    new DeliveryResult.Sent();
            case MailParseException ignored ->
                    rejected("INVALID_MESSAGE", "The email could not be parsed.");
            case MailPreparationException ignored ->
                    rejected("INVALID_MESSAGE", "The email could not be prepared.");
            case IllegalArgumentException ignored ->
                    rejected("INVALID_MESSAGE", "The email contains invalid values.");
            case MailException ignored ->
                    new DeliveryResult.RetryableFailure(new FailureDetail(
                            "SMTP_DELIVERY_FAILED", "The SMTP server did not confirm delivery."));
            default -> new DeliveryResult.RetryableFailure(new FailureDetail(
                    "DELIVERY_FAILED", "Delivery failed unexpectedly."));
        };
    }

    private DeliveryResult.Rejected rejected(String code, String message) {
        return new DeliveryResult.Rejected(new FailureDetail(code, message));
    }
}
