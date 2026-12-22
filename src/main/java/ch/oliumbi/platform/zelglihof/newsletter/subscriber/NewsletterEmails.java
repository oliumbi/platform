package ch.oliumbi.platform.zelglihof.newsletter.subscriber;

import ch.oliumbi.platform.messaging.api.EmailMessage;
import ch.oliumbi.platform.messaging.api.TemplateService;
import java.net.URI;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class NewsletterEmails {

    public static final String CONFIRMATION_TEMPLATE = "zelglihof.newsletter.confirmation@v1";
    public static final String WELCOME_TEMPLATE = "zelglihof.newsletter.welcome@v1";
    public static final String CAMPAIGN_TEMPLATE = "zelglihof.newsletter.campaign@v1";
    public static final String CAMPAIGN_TEST_TEMPLATE = "zelglihof.newsletter.campaign-test@v1";

    private static final String SITE = "zelglihof";
    private static final String MAILBOX = "zelglihof-newsletter";
    private static final String COMPANY = "Familienbetrieb Habegger \u00b7 5506 M\u00e4genwil";
    private static final String REASON =
            "Du erh\u00e4ltst diese E-Mail, weil du den Hofpost-Newsletter abonniert hast.";
    private static final String UNSUBSCRIBE_LABEL = "Newsletter abbestellen";
    private static final String TEST_NOTE =
            "Testversand \u2013 der Abmeldelink ist nur f\u00fcr eingetragene Abonnentinnen und Abonnenten aktiv.";

    private final TemplateService templates;
    private final String publicUrl;
    private final String sender;
    private final String replyTo;

    public NewsletterEmails(
            TemplateService templates,
            @Value("${ZELGLIHOF_PUBLIC_URL:http://localhost:8003}") String publicUrl,
            @Value("${ZELGLIHOF_NEWSLETTER_EMAIL:newsletter@zelglihof-maegenwil.ch}") String sender,
            @Value("${ZELGLIHOF_REQUESTS_EMAIL:hof@zelglihof-maegenwil.ch}") String replyTo) {
        this.templates = templates;
        this.publicUrl = publicUrl;
        this.sender = sender;
        this.replyTo = replyTo;
    }

    public EmailMessage confirmation(String recipient, String token) {
        var confirmUrl = url("/newsletter/confirm/" + token);
        var text = templates.render(CONFIRMATION_TEMPLATE, Map.of("confirmUrl", confirmUrl));
        var html = "<p>Bitte best\u00e4tige deine Anmeldung innerhalb von 48 Stunden:</p>"
                + "<p><a href=\"" + escapeHtml(confirmUrl) + "\">Anmeldung best\u00e4tigen</a></p>"
                + "<p>Falls du dich nicht angemeldet hast, kannst du diese Nachricht ignorieren.</p>";
        return new EmailMessage(
                SITE, sender, recipient, replyTo, "Newsletter best\u00e4tigen", text, frame(html), MAILBOX, null, null);
    }

    public EmailMessage welcome(String recipient, String unsubscribeToken) {
        var unsubscribeUrl = url("/newsletter/unsubscribe/" + unsubscribeToken);
        var text = templates.render(WELCOME_TEMPLATE, Map.of("unsubscribeUrl", unsubscribeUrl));
        var html =
                "<p>Danke f\u00fcr deine Anmeldung. Ab jetzt bekommst du die Hofpost, wenn es vom Hof etwas zu erz\u00e4hlen gibt.</p>"
                        + footer(unsubscribeUrl, null);
        return new EmailMessage(
                SITE,
                sender,
                recipient,
                replyTo,
                "Willkommen beim Zelglihof",
                text,
                frame(html),
                MAILBOX,
                null,
                unsubscribeUrl);
    }

    public EmailMessage campaign(
            UUID campaignId, String subject, String body, String recipient, String unsubscribeToken) {
        var unsubscribeUrl = url("/newsletter/unsubscribe/" + unsubscribeToken);
        var text = templates.render(
                CAMPAIGN_TEMPLATE,
                Map.of(
                        "body", body,
                        "unsubscribeUrl", unsubscribeUrl));
        var html = "<p>" + escapeHtml(body).replace("\n", "<br>") + "</p>" + footer(unsubscribeUrl, null);
        return new EmailMessage(
                SITE, sender, recipient, replyTo, subject, text, frame(html), MAILBOX, campaignId, unsubscribeUrl);
    }

    public EmailMessage campaignTest(String subject, String body, String recipient, String unsubscribeToken) {
        var unsubscribeUrl = unsubscribeToken == null ? null : url("/newsletter/unsubscribe/" + unsubscribeToken);
        var footerText = unsubscribeUrl == null ? TEST_NOTE : UNSUBSCRIBE_LABEL + ": " + unsubscribeUrl;
        var text = templates.render(
                CAMPAIGN_TEST_TEMPLATE,
                Map.of(
                        "body", body,
                        "footer", footerText));
        var html = "<p>" + escapeHtml(body).replace("\n", "<br>") + "</p>"
                + footer(unsubscribeUrl, unsubscribeUrl == null ? TEST_NOTE : null);
        return new EmailMessage(
                SITE,
                sender,
                recipient,
                replyTo,
                "[Test] " + subject,
                text,
                frame(html),
                MAILBOX,
                null,
                unsubscribeUrl);
    }

    private String url(String path) {
        return URI.create(publicUrl).resolve(path).toString();
    }

    private static String frame(String bodyHtml) {
        return "<!doctype html><html lang=\"de\"><head><meta charset=\"utf-8\"><title>Hofpost</title></head>"
                + "<body><table role=\"presentation\" width=\"100%\"><tr><td>"
                + "<p><strong>Zelglihof</strong> Hofpost</p>"
                + bodyHtml
                + "<p>" + escapeHtml(COMPANY) + "<br>" + escapeHtml(REASON) + "</p>"
                + "</td></tr></table></body></html>";
    }

    private static String footer(String unsubscribeUrl, String testNote) {
        var parts = new StringBuilder();
        if (testNote != null) {
            parts.append("<p>").append(escapeHtml(testNote)).append("</p>");
        }
        if (unsubscribeUrl != null) {
            parts.append("<p><a href=\"")
                    .append(escapeHtml(unsubscribeUrl))
                    .append("\">")
                    .append(escapeHtml(UNSUBSCRIBE_LABEL))
                    .append("</a></p>");
        }
        return parts.toString();
    }

    private static String escapeHtml(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#039;");
    }
}
