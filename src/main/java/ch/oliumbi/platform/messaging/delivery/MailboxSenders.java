package ch.oliumbi.platform.messaging.delivery;

import ch.oliumbi.platform.messaging.config.MessagingProperties;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Component;

/*
 * One SMTP transport per mailbox key. The provider rejects a From address
 * that does not belong to the authenticated mailbox, so the producer chooses
 * the mailbox and the delivery layer verifies the sender matches it.
 */
@Component
public class MailboxSenders {

    private static final int TIMEOUT_MS = 5000;

    private final Map<String, Sender> senders;

    @Autowired
    public MailboxSenders(MessagingProperties properties) {
        this(create(properties));
    }

    MailboxSenders(Map<String, Sender> senders) {
        if (senders == null || senders.isEmpty()) {
            throw new IllegalStateException("At least one messaging mailbox must be configured");
        }
        this.senders = Map.copyOf(senders);
    }

    private static Map<String, Sender> create(MessagingProperties properties) {
        if (properties.mailboxes() == null || properties.mailboxes().isEmpty()) {
            return Map.of();
        }
        var configured = new LinkedHashMap<String, Sender>();
        properties
                .mailboxes()
                .forEach((key, mailbox) -> configured.put(
                        key, new Sender(create(mailbox), mailbox.sender().trim().toLowerCase(Locale.ROOT))));
        return configured;
    }

    public Optional<Sender> find(String mailbox) {
        return Optional.ofNullable(senders.get(mailbox));
    }

    public record Sender(JavaMailSender mailSender, String sender) {}

    private static JavaMailSenderImpl create(MessagingProperties.Mailbox mailbox) {
        var sender = new JavaMailSenderImpl();
        sender.setHost(mailbox.host());
        sender.setPort(mailbox.port());
        sender.setUsername(mailbox.username());
        sender.setPassword(mailbox.password());
        sender.setDefaultEncoding("UTF-8");
        var properties = new Properties();
        properties.setProperty("mail.smtp.auth", Boolean.toString(mailbox.auth()));
        properties.setProperty("mail.smtp.starttls.enable", Boolean.toString(mailbox.tls()));
        properties.setProperty("mail.smtp.starttls.required", Boolean.toString(mailbox.tlsRequired()));
        properties.setProperty("mail.smtp.connectiontimeout", Integer.toString(TIMEOUT_MS));
        properties.setProperty("mail.smtp.timeout", Integer.toString(TIMEOUT_MS));
        properties.setProperty("mail.smtp.writetimeout", Integer.toString(TIMEOUT_MS));
        sender.setJavaMailProperties(properties);
        return sender;
    }
}
