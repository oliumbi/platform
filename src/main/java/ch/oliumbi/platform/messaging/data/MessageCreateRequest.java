package ch.oliumbi.platform.messaging.data;

import ch.oliumbi.platform.messaging.domain.DeliveryClaim;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record MessageCreateRequest(
        @NotBlank String site,

        @NotBlank @Pattern(regexp = "\\Aemail\\z", message = "type must be 'email'")
        String type,

        @NotBlank @Email String sender,
        @NotBlank @Email String recipient,
        @Email String replyTo,
        // The subject is written verbatim into the MIME header; line breaks there would smuggle headers.
        @NotBlank @Pattern(regexp = "[^\\r\\n]*", message = "subject must not contain line breaks") @Size(max = 200)
        String subject,

        @NotBlank @Size(max = 65536) String text,
        @Size(max = 262144) String html,
        // Absolute URL only; the delivery layer wraps it in angle brackets and
        // rejects line breaks so the header cannot be smuggled into.
        @Size(max = 2048)
        @Pattern(regexp = "\\Ahttps?://[^\\r\\n]+\\z", message = "listUnsubscribe must be an absolute http(s) URL")
        String listUnsubscribe,

        @NotBlank @Size(max = 64) @Pattern(regexp = "[a-z0-9]+(?:-[a-z0-9]+)*")
        String mailbox,

        UUID correlationId) {

    public static MessageCreateRequest fromClaim(DeliveryClaim claim) {
        return new MessageCreateRequest(
                claim.site(),
                claim.type(),
                claim.sender(),
                claim.recipient(),
                claim.replyTo(),
                claim.subject(),
                claim.text(),
                claim.html(),
                claim.listUnsubscribe(),
                claim.mailbox(),
                claim.correlationId());
    }
}
