package ch.oliumbi.platform.jublawoma.donations;

import ch.oliumbi.platform.messaging.api.EmailMessage;
import ch.oliumbi.platform.messaging.api.TemplateService;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class DonationEmails {

    public static final String NOTIFICATION_TEMPLATE = "jublawoma.donation.notification@v1";
    private static final String SITE = "jublawoma";
    private static final String DEFAULT_MAILBOX = "default";

    private final TemplateService templates;

    public DonationEmails(TemplateService templates) {
        this.templates = templates;
    }

    public EmailMessage notification(
            DonationCommitmentRequest input,
            String donationTitle,
            String itemName,
            String unit,
            String reference,
            String recipientEmail,
            String senderEmail) {
        var text = templates.render(
                NOTIFICATION_TEMPLATE,
                Map.of(
                        "donation",
                        donationTitle,
                        "item",
                        itemName,
                        "quantity",
                        input.quantity(),
                        "unit",
                        unit,
                        "name",
                        input.name(),
                        "phone",
                        input.phone(),
                        "note",
                        input.note() == null || input.note().isBlank() ? "\u2014" : input.note(),
                        "reference",
                        reference));
        return new EmailMessage(
                SITE,
                senderEmail,
                recipientEmail,
                null,
                "Neue Spenden-Zusage",
                text,
                html(text),
                DEFAULT_MAILBOX,
                null);
    }

    private static String html(String text) {
        var escaped = text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#039;");
        return "<p>" + escaped.replace("\n", "<br>") + "</p>";
    }
}
