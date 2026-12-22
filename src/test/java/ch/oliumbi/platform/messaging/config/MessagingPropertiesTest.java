package ch.oliumbi.platform.messaging.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

class MessagingPropertiesTest {

    @Test
    void safeLocalDefaultsConfigureBothMailboxes() {
        var properties = MessagingProperties.from(new StandardEnvironment());

        assertThat(properties.mailboxes()).containsOnlyKeys("default", "zelglihof-newsletter");
        var defaultMailbox = properties.mailboxes().get("default");
        assertThat(defaultMailbox.host()).isEqualTo("localhost");
        assertThat(defaultMailbox.port()).isEqualTo(1025);
        assertThat(defaultMailbox.auth()).isFalse();
        assertThat(defaultMailbox.tls()).isFalse();
        assertThat(defaultMailbox.tlsRequired()).isFalse();
        assertThat(defaultMailbox.sender()).isEqualTo("root@oliumbi.ch");
        var newsletter = properties.mailboxes().get("zelglihof-newsletter");
        assertThat(newsletter.host()).isEqualTo("localhost");
        assertThat(newsletter.port()).isEqualTo(1025);
        assertThat(newsletter.sender()).isEqualTo("newsletter@zelglihof-maegenwil.ch");
    }

    @Test
    void resolvesExplicitSmtpAndNewsletterEnvironmentVariables() {
        var environment = new StandardEnvironment();
        environment
                .getPropertySources()
                .addFirst(new MapPropertySource(
                        "test",
                        Map.ofEntries(
                                Map.entry("MESSAGING_SMTP_HOST", "smtp.example.test"),
                                Map.entry("MESSAGING_SMTP_PORT", "587"),
                                Map.entry("MESSAGING_SMTP_USERNAME", "root@oliumbi.ch"),
                                Map.entry("MESSAGING_SMTP_PASSWORD", "secret"),
                                Map.entry("MESSAGING_SMTP_AUTH", "true"),
                                Map.entry("MESSAGING_SMTP_TLS", "true"),
                                Map.entry("MESSAGING_SMTP_TLS_REQUIRED", "true"),
                                Map.entry("MESSAGING_SENDER_EMAIL", "root@oliumbi.ch"),
                                Map.entry("MESSAGING_NEWSLETTER_SMTP_HOST", "newsletter.example.test"),
                                Map.entry("MESSAGING_NEWSLETTER_SMTP_PORT", "465"),
                                Map.entry("MESSAGING_NEWSLETTER_SMTP_USERNAME", "newsletter@zelglihof-maegenwil.ch"),
                                Map.entry("MESSAGING_NEWSLETTER_SMTP_PASSWORD", "newsletter-secret"),
                                Map.entry("MESSAGING_NEWSLETTER_SMTP_AUTH", "true"),
                                Map.entry("MESSAGING_NEWSLETTER_SMTP_TLS", "true"),
                                Map.entry("MESSAGING_NEWSLETTER_SMTP_TLS_REQUIRED", "true"),
                                Map.entry("MESSAGING_NEWSLETTER_SENDER_EMAIL", "newsletter@zelglihof-maegenwil.ch"))));

        var properties = MessagingProperties.from(environment);

        var defaultMailbox = properties.mailboxes().get("default");
        assertThat(defaultMailbox.host()).isEqualTo("smtp.example.test");
        assertThat(defaultMailbox.port()).isEqualTo(587);
        assertThat(defaultMailbox.username()).isEqualTo("root@oliumbi.ch");
        assertThat(defaultMailbox.password()).isEqualTo("secret");
        assertThat(defaultMailbox.auth()).isTrue();
        assertThat(defaultMailbox.tls()).isTrue();
        assertThat(defaultMailbox.tlsRequired()).isTrue();
        assertThat(defaultMailbox.sender()).isEqualTo("root@oliumbi.ch");
        var newsletter = properties.mailboxes().get("zelglihof-newsletter");
        assertThat(newsletter.host()).isEqualTo("newsletter.example.test");
        assertThat(newsletter.port()).isEqualTo(465);
        assertThat(newsletter.sender()).isEqualTo("newsletter@zelglihof-maegenwil.ch");
    }

    @Test
    void newsletterFallsBackToDefaultSmtpConnectionValues() {
        var environment = new StandardEnvironment();
        environment
                .getPropertySources()
                .addFirst(new MapPropertySource(
                        "test",
                        Map.of(
                                "MESSAGING_SMTP_HOST", "smtp.example.test",
                                "MESSAGING_SMTP_PORT", "2525",
                                "MESSAGING_SMTP_AUTH", "true",
                                "MESSAGING_SMTP_TLS", "true")));

        var newsletter = MessagingProperties.from(environment).mailboxes().get("zelglihof-newsletter");

        assertThat(newsletter.host()).isEqualTo("smtp.example.test");
        assertThat(newsletter.port()).isEqualTo(2525);
        assertThat(newsletter.auth()).isTrue();
        assertThat(newsletter.tls()).isTrue();
    }

    @Test
    void rejectsInvalidPortAndBooleanValues() {
        var invalidPort = new StandardEnvironment();
        invalidPort.getPropertySources().addFirst(new MapPropertySource("test", Map.of("MESSAGING_SMTP_PORT", "abc")));
        assertThatThrownBy(() -> MessagingProperties.from(invalidPort)).isInstanceOf(IllegalArgumentException.class);

        var invalidFlag = new StandardEnvironment();
        invalidFlag
                .getPropertySources()
                .addFirst(new MapPropertySource("test", Map.of("MESSAGING_SMTP_AUTH", "maybe")));
        assertThatThrownBy(() -> MessagingProperties.from(invalidFlag)).isInstanceOf(IllegalArgumentException.class);
    }
}
