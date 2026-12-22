package ch.oliumbi.platform.messaging.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.oliumbi.platform.messaging.config.MessagingProperties;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSenderImpl;

class MailboxSendersTest {

    @Test
    void configuresSmtpAuthTlsAndTimeoutsPerMailbox() {
        var properties = new MessagingProperties(Map.of(
                "default",
                        new MessagingProperties.Mailbox(
                                "smtp.example.test",
                                587,
                                "root@oliumbi.ch",
                                "secret",
                                true,
                                true,
                                true,
                                "Root@Oliumbi.ch"),
                "zelglihof-newsletter",
                        new MessagingProperties.Mailbox(
                                "newsletter.example.test",
                                465,
                                "newsletter@zelglihof-maegenwil.ch",
                                "news-secret",
                                true,
                                false,
                                false,
                                "newsletter@zelglihof-maegenwil.ch")));

        var senders = new MailboxSenders(properties);

        var defaultSender = senders.find("default").orElseThrow();
        assertThat(defaultSender.sender()).isEqualTo("root@oliumbi.ch");
        var defaultMailer = (JavaMailSenderImpl) defaultSender.mailSender();
        assertThat(defaultMailer.getHost()).isEqualTo("smtp.example.test");
        assertThat(defaultMailer.getPort()).isEqualTo(587);
        assertThat(defaultMailer.getUsername()).isEqualTo("root@oliumbi.ch");
        assertThat(defaultMailer.getPassword()).isEqualTo("secret");
        assertThat(defaultMailer.getDefaultEncoding()).isEqualTo("UTF-8");
        assertThat(defaultMailer.getJavaMailProperties().getProperty("mail.smtp.auth"))
                .isEqualTo("true");
        assertThat(defaultMailer.getJavaMailProperties().getProperty("mail.smtp.starttls.enable"))
                .isEqualTo("true");
        assertThat(defaultMailer.getJavaMailProperties().getProperty("mail.smtp.starttls.required"))
                .isEqualTo("true");
        assertThat(defaultMailer.getJavaMailProperties().getProperty("mail.smtp.connectiontimeout"))
                .isEqualTo("5000");
        assertThat(defaultMailer.getJavaMailProperties().getProperty("mail.smtp.timeout"))
                .isEqualTo("5000");
        assertThat(defaultMailer.getJavaMailProperties().getProperty("mail.smtp.writetimeout"))
                .isEqualTo("5000");

        var newsletterMailer = (JavaMailSenderImpl)
                senders.find("zelglihof-newsletter").orElseThrow().mailSender();
        assertThat(newsletterMailer.getHost()).isEqualTo("newsletter.example.test");
        assertThat(newsletterMailer.getPort()).isEqualTo(465);
        assertThat(newsletterMailer.getJavaMailProperties().getProperty("mail.smtp.starttls.enable"))
                .isEqualTo("false");
    }

    @Test
    void rejectsAnEmptyMailboxConfiguration() {
        assertThatThrownBy(() -> new MailboxSenders(Map.of())).isInstanceOf(IllegalStateException.class);
    }
}
