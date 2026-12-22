package ch.oliumbi.platform.notifications.service;

import ch.oliumbi.platform.identity.api.AccountService;
import ch.oliumbi.platform.identity.api.ActorResponse;
import ch.oliumbi.platform.notifications.api.NotificationPreferenceRequest;
import ch.oliumbi.platform.notifications.api.NotificationPreferenceResponse;
import ch.oliumbi.platform.notifications.data.AccountNotificationEntity;
import ch.oliumbi.platform.notifications.data.AccountNotificationId;
import ch.oliumbi.platform.notifications.data.AccountNotificationRepository;
import ch.oliumbi.platform.shared.web.ApiException;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationPreferencesService {

    private final AccountNotificationRepository preferences;
    private final AccountService accounts;

    public NotificationPreferencesService(AccountNotificationRepository preferences, AccountService accounts) {
        this.preferences = preferences;
        this.accounts = accounts;
    }

    @Transactional(readOnly = true)
    public NotificationPreferenceResponse get(ActorResponse actor, UUID accountId) {
        var target = accountId == null ? actor.id() : accountId;
        var allowedEvents = NotificationAccess.allowedEvents(targetPermissions(actor, target));
        var existing = new HashMap<String, AccountNotificationEntity>();
        if (!allowedEvents.isEmpty()) {
            preferences.findByAccountId(target).forEach(row -> existing.put(row.getEvent(), row));
        }
        var settings = allowedEvents.stream()
                .map(event -> {
                    var row = existing.get(event);
                    return new NotificationPreferenceResponse.Setting(
                            event, row == null || row.isInApp(), row == null || row.isEmailEnabled());
                })
                .toList();
        return new NotificationPreferenceResponse(settings);
    }

    @Transactional
    public void set(ActorResponse actor, NotificationPreferenceRequest request) {
        if (!NotificationAccess.isKnownEvent(request.event())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", "Unknown notification event");
        }
        var inApp = request.inApp();
        var email = request.email();
        if (inApp == null || email == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", "Notification channels are required");
        }
        var target = request.accountId() == null ? actor.id() : request.accountId();
        var targetPermissions = targetPermissions(actor, target);
        if (!NotificationAccess.canManage(targetPermissions, NotificationAccess.eventSite(request.event()))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "auth.forbidden", "Not authorized");
        }
        var now = OffsetDateTime.now();
        var id = new AccountNotificationId(target, request.event());
        var preference = preferences
                .findById(id)
                .map(existing -> {
                    existing.update(inApp, email, now);
                    return existing;
                })
                .orElseGet(() -> new AccountNotificationEntity(target, request.event(), inApp, email, now));
        preferences.save(preference);
    }

    private List<String> targetPermissions(ActorResponse actor, UUID target) {
        var actorPermissions = actor.permissions() == null ? List.<String>of() : actor.permissions();
        if (target.equals(actor.id())) {
            return actorPermissions;
        }
        if (!actorPermissions.contains(NotificationAccess.STUDIO_ADMIN)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "auth.forbidden", "Not authorized");
        }
        return accounts.permissionNames(target);
    }
}
