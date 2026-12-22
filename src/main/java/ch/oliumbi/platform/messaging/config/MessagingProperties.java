package ch.oliumbi.platform.messaging.config;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.core.env.Environment;

public record MessagingProperties(Map<String, Mailbox> mailboxes) {

    public static final String DEFAULT_MAILBOX = "default";
    public static final String NEWSLETTER_MAILBOX = "zelglihof-newsletter";

    public MessagingProperties {
        if (mailboxes == null || mailboxes.isEmpty()) {
            throw new IllegalArgumentException("At least one messaging mailbox must be configured");
        }
        mailboxes = Map.copyOf(mailboxes);
    }

    public record Mailbox(
            String host,
            int port,
            String username,
            String password,
            boolean auth,
            boolean tls,
            boolean tlsRequired,
            String sender) {

        public Mailbox {
            if (host == null || host.isBlank()) {
                throw new IllegalArgumentException("Mailbox host must not be blank");
            }
            if (port < 1 || port > 65535) {
                throw new IllegalArgumentException("Mailbox port must be between 1 and 65535");
            }
            if (sender == null || sender.isBlank()) {
                throw new IllegalArgumentException("Mailbox sender must not be blank");
            }
            username = username == null ? "" : username;
            password = password == null ? "" : password;
        }
    }

    public static MessagingProperties from(Environment environment) {
        var defaultHost = value(environment, "messaging.mailboxes.default.host", "MESSAGING_SMTP_HOST", "localhost")
                .trim();
        var defaultPort = port(environment, "messaging.mailboxes.default.port", "MESSAGING_SMTP_PORT", 1025);
        var defaultUsername = value(environment, "messaging.mailboxes.default.username", "MESSAGING_SMTP_USERNAME", "");
        var defaultPassword = value(environment, "messaging.mailboxes.default.password", "MESSAGING_SMTP_PASSWORD", "");
        var defaultAuth = flag(environment, "messaging.mailboxes.default.auth", "MESSAGING_SMTP_AUTH", false);
        var defaultTls = flag(environment, "messaging.mailboxes.default.tls", "MESSAGING_SMTP_TLS", false);
        var defaultTlsRequired =
                flag(environment, "messaging.mailboxes.default.tls-required", "MESSAGING_SMTP_TLS_REQUIRED", false);
        var defaultSender = value(
                        environment, "messaging.mailboxes.default.sender", "MESSAGING_SENDER_EMAIL", "root@oliumbi.ch")
                .trim();

        var newsletterHost = value(
                        environment,
                        "messaging.mailboxes.zelglihof-newsletter.host",
                        "MESSAGING_NEWSLETTER_SMTP_HOST",
                        defaultHost)
                .trim();
        var newsletterPort = port(
                environment,
                "messaging.mailboxes.zelglihof-newsletter.port",
                "MESSAGING_NEWSLETTER_SMTP_PORT",
                defaultPort);
        var newsletterUsername = value(
                environment,
                "messaging.mailboxes.zelglihof-newsletter.username",
                "MESSAGING_NEWSLETTER_SMTP_USERNAME",
                "");
        var newsletterPassword = value(
                environment,
                "messaging.mailboxes.zelglihof-newsletter.password",
                "MESSAGING_NEWSLETTER_SMTP_PASSWORD",
                "");
        var newsletterAuth = flag(
                environment,
                "messaging.mailboxes.zelglihof-newsletter.auth",
                "MESSAGING_NEWSLETTER_SMTP_AUTH",
                defaultAuth);
        var newsletterTls = flag(
                environment,
                "messaging.mailboxes.zelglihof-newsletter.tls",
                "MESSAGING_NEWSLETTER_SMTP_TLS",
                defaultTls);
        var newsletterTlsRequired = flag(
                environment,
                "messaging.mailboxes.zelglihof-newsletter.tls-required",
                "MESSAGING_NEWSLETTER_SMTP_TLS_REQUIRED",
                defaultTlsRequired);
        var newsletterSender = value(
                        environment,
                        "messaging.mailboxes.zelglihof-newsletter.sender",
                        "MESSAGING_NEWSLETTER_SENDER_EMAIL",
                        "newsletter@zelglihof-maegenwil.ch")
                .trim();

        var configured = new LinkedHashMap<String, Mailbox>();
        configured.put(
                DEFAULT_MAILBOX,
                new Mailbox(
                        defaultHost,
                        defaultPort,
                        defaultUsername,
                        defaultPassword,
                        defaultAuth,
                        defaultTls,
                        defaultTlsRequired,
                        defaultSender));
        configured.put(
                NEWSLETTER_MAILBOX,
                new Mailbox(
                        newsletterHost,
                        newsletterPort,
                        newsletterUsername,
                        newsletterPassword,
                        newsletterAuth,
                        newsletterTls,
                        newsletterTlsRequired,
                        newsletterSender));
        return new MessagingProperties(configured);
    }

    private static String value(Environment environment, String propertyName, String environmentName, String fallback) {
        var property = environment.getProperty(propertyName);
        if (property != null && !property.isBlank()) {
            return property;
        }
        var environmentValue = environment.getProperty(environmentName);
        if (environmentValue != null && !environmentValue.isBlank()) {
            return environmentValue;
        }
        return fallback;
    }

    private static int port(Environment environment, String propertyName, String environmentName, int fallback) {
        var value = value(environment, propertyName, environmentName, Integer.toString(fallback))
                .trim();
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid SMTP port: " + value, exception);
        }
    }

    private static boolean flag(
            Environment environment, String propertyName, String environmentName, boolean fallback) {
        var value = value(environment, propertyName, environmentName, Boolean.toString(fallback))
                .trim();
        if ("true".equalsIgnoreCase(value)) {
            return true;
        }
        if ("false".equalsIgnoreCase(value)) {
            return false;
        }
        throw new IllegalArgumentException("Invalid boolean configuration value: " + value);
    }
}
