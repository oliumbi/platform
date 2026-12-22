package ch.oliumbi.platform.zelglihof.reservations;

import ch.oliumbi.platform.messaging.api.EmailMessage;
import ch.oliumbi.platform.messaging.api.TemplateService;
import ch.oliumbi.platform.zelglihof.products.ProductVariantEntity;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class ReservationEmails {

    public static final String NOTIFICATION_TEMPLATE = "zelglihof.reservation.notification@v1";
    public static final String CONFIRMATION_TEMPLATE = "zelglihof.reservation.confirmation@v1";
    private static final String SITE = "zelglihof";
    private static final String DEFAULT_MAILBOX = "default";

    private final TemplateService templates;

    public ReservationEmails(TemplateService templates) {
        this.templates = templates;
    }

    public EmailMessage notification(ReservationRequest input,
                                     ProductVariantEntity variant,
                                     String reference,
                                     String recipientEmail,
                                     String senderEmail) {
        return message(
                recipientEmail,
                blankToNull(input.email()),
                "Neue Reservation",
                render(NOTIFICATION_TEMPLATE, input, variant, reference),
                senderEmail);
    }

    public EmailMessage confirmation(ReservationRequest input,
                                     ProductVariantEntity variant,
                                     String reference,
                                     String inboxEmail,
                                     String senderEmail) {
        return message(
                input.email(),
                inboxEmail,
                "Deine Reservation beim Zelglihof",
                render(CONFIRMATION_TEMPLATE, input, variant, reference),
                senderEmail);
    }

    private String render(String template, ReservationRequest input, ProductVariantEntity variant, String reference) {
        return templates.render(template, Map.of(
                "name", input.name(),
                "phone", input.phone(),
                "email", blankToEmpty(input.email()),
                "product", variant.getProduct().getName(),
                "variant", variant.getName(),
                "quantity", String.valueOf(input.quantity()),
                "note", blankToEmpty(input.note()),
                "reference", reference));
    }

    private static EmailMessage message(String recipient,
                                        String replyTo,
                                        String subject,
                                        String text,
                                        String sender) {
        return new EmailMessage(SITE, sender, recipient, replyTo, subject, text, html(text), DEFAULT_MAILBOX, null);
    }

    private static String html(String text) {
        var escaped = text
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#039;");
        return "<p>" + escaped.replace("\n", "<br>") + "</p>";
    }

    private static String blankToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
