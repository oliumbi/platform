package ch.oliumbi.platform.zelglihof.inquiries;

import ch.oliumbi.platform.messaging.api.EmailMessage;
import ch.oliumbi.platform.messaging.api.TemplateService;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class InquiryEmails {

    public static final String NOTIFICATION_TEMPLATE = "zelglihof.inquiry.notification@v1";
    private static final String SITE = "zelglihof";
    private static final String DEFAULT_MAILBOX = "default";

    private final TemplateService templates;

    public InquiryEmails(TemplateService templates) {
        this.templates = templates;
    }

    public EmailMessage notification(InquiryRequest input,
                                     String reference,
                                     String recipientEmail,
                                     String senderEmail) {
        var subjectLabel = subjectLabel(input.subject());
        var values = Map.<String, Object>of(
                "name", input.name(),
                "email", input.email() == null ? "\u2014" : input.email(),
                "phone", input.phone(),
                "subject", subjectLabel,
                "message", input.message(),
                "reference", reference);
        var text = templates.render(NOTIFICATION_TEMPLATE, values);
        return new EmailMessage(
                SITE,
                senderEmail,
                recipientEmail,
                input.email(),
                "Neue Hofanfrage",
                text,
                html(text),
                DEFAULT_MAILBOX,
                null);
    }

    static String subjectLabel(String subject) {
        return switch (subject) {
            case "hofladen" -> "Hofladen";
            case "reservation" -> "Reservation";
            case "hof" -> "Hof";
            default -> "Allgemein";
        };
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
}
