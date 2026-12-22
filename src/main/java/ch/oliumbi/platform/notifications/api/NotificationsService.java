package ch.oliumbi.platform.notifications.api;

import ch.oliumbi.platform.messaging.api.EmailMessage;
import ch.oliumbi.platform.messaging.api.QueueService;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationsService {

    private static final Logger log = LoggerFactory.getLogger(NotificationsService.class);
    private static final int TITLE_MAX = 240;
    private static final int BODY_MAX = 4000;

    private final JdbcTemplate jdbc;
    private final QueueService queue;

    public NotificationsService(JdbcTemplate jdbc, QueueService queue) {
        this.jdbc = jdbc;
        this.queue = queue;
    }

    @Transactional
    public void dispatch(NotificationContent content, Function<NotificationRecipient, EmailMessage> emailFactory) {
        var recipients = recipients(content);
        if (recipients.isEmpty()) {
            log.warn("notification skipped: no eligible recipients site={} event={} entity={} entityId={}",
                    content.site(), content.event(), content.entity(), content.entityId());
            return;
        }
        var title = bound(content.title().trim().isEmpty() ? content.event() : content.title(), TITLE_MAX);
        var body = bound(content.body(), BODY_MAX);
        var now = OffsetDateTime.now();
        for (var recipient : recipients) {
            if (recipient.inApp()) {
                jdbc.update("""
                        INSERT INTO studio.notification (id, account_id, site, event, entity, entity_id, title, body, created_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """, UUID.randomUUID(), recipient.accountId(), content.site(), content.event(), content.entity(),
                        content.entityId(), title, body, now);
            }
            if (recipient.emailEnabled()) {
                queue.enqueue(emailFactory.apply(recipient));
            }
        }
    }

    private List<NotificationRecipient> recipients(NotificationContent content) {
        var preferences = new HashMap<UUID, boolean[]>();
        jdbc.query("select account_id, in_app, email from studio.account_notification where event = ?",
                statement -> statement.setString(1, content.event()),
                resultSet -> {
                    preferences.put(
                            resultSet.getObject("account_id", UUID.class),
                            new boolean[]{resultSet.getBoolean("in_app"), resultSet.getBoolean("email")});
                });
        return jdbc.query("select account_id, name, email from studio.notification_recipient where site = ? order by account_id",
                (resultSet, row) -> {
                    var accountId = resultSet.getObject("account_id", UUID.class);
                    var preference = preferences.getOrDefault(accountId, new boolean[]{true, true});
                    return new NotificationRecipient(accountId, resultSet.getString("name"), resultSet.getString("email"),
                            preference[0], preference[1]);
                }, content.site());
    }

    private static String bound(String value, int max) {
        var characters = value.codePoints().toArray();
        if (characters.length <= max) {
            return value;
        }
        return new String(characters, 0, max - 1) + "…";
    }
}
