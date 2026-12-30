package ch.oliumbi.platform.notifications.api;

import ch.oliumbi.platform.messaging.api.EmailMessage;
import ch.oliumbi.platform.messaging.api.QueueService;
import ch.oliumbi.platform.notifications.data.AccountNotificationRepository;
import ch.oliumbi.platform.notifications.data.NotificationEntity;
import ch.oliumbi.platform.notifications.data.NotificationRepository;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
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
    private static final long NO_RECIPIENT_LOG_INTERVAL_MS = 60_000;

    private final JdbcTemplate jdbc;
    private final QueueService queue;
    private final NotificationRepository notifications;
    private final AccountNotificationRepository preferences;
    private final ConcurrentHashMap<String, Long> lastNoRecipientLoggedAt = new ConcurrentHashMap<>();

    public NotificationsService(
            JdbcTemplate jdbc,
            QueueService queue,
            NotificationRepository notifications,
            AccountNotificationRepository preferences) {
        this.jdbc = jdbc;
        this.queue = queue;
        this.notifications = notifications;
        this.preferences = preferences;
    }

    @Transactional
    public void dispatch(NotificationContent content, Function<NotificationRecipient, EmailMessage> emailFactory) {
        var recipients = recipients(content);
        if (recipients.isEmpty()) {
            logNoRecipients(content);
            return;
        }
        var trimmedTitle = content.title() == null ? "" : content.title().trim();
        var title = bound(trimmedTitle.isEmpty() ? content.event() : trimmedTitle, TITLE_MAX);
        var body = bound(content.body(), BODY_MAX);
        var now = OffsetDateTime.now();
        for (var recipient : recipients) {
            if (recipient.inApp()) {
                notifications.save(new NotificationEntity(
                        recipient.accountId(),
                        content.site(),
                        content.event(),
                        content.entity(),
                        content.entityId(),
                        title,
                        body,
                        now));
            }
            if (recipient.emailEnabled()) {
                queue.enqueue(emailFactory.apply(recipient));
            }
        }
    }

    private void logNoRecipients(NotificationContent content) {
        var key = content.site() + ":" + content.event();
        var now = System.currentTimeMillis();
        var previous = lastNoRecipientLoggedAt.get(key);
        if (previous != null && now - previous < NO_RECIPIENT_LOG_INTERVAL_MS) {
            return;
        }
        lastNoRecipientLoggedAt.put(key, now);
        log.warn(
                "notification skipped: no eligible recipients site={} event={} entity={} entityId={}",
                content.site(),
                content.event(),
                content.entity(),
                content.entityId());
    }

    private List<NotificationRecipient> recipients(NotificationContent content) {
        var preferenceRows = new HashMap<UUID, boolean[]>();
        for (var preference : preferences.findByEvent(content.event())) {
            preferenceRows.put(
                    preference.getAccountId(), new boolean[] {preference.isInApp(), preference.isEmailEnabled()});
        }
        // The security-definer notification_recipient view resolves effective
        // site recipients under row-level security; keep that read model in SQL.
        return jdbc.query(
                "select account_id, name, email from studio.notification_recipient where site = ? order by account_id",
                (resultSet, row) -> {
                    var accountId = resultSet.getObject("account_id", UUID.class);
                    var preference = preferenceRows.getOrDefault(accountId, new boolean[] {true, true});
                    return new NotificationRecipient(
                            accountId,
                            resultSet.getString("name"),
                            resultSet.getString("email"),
                            preference[0],
                            preference[1]);
                },
                content.site());
    }

    private static String bound(String value, int max) {
        var characters = value.codePoints().toArray();
        if (characters.length <= max) {
            return value;
        }
        return new String(characters, 0, max - 1) + "\u2026";
    }
}
