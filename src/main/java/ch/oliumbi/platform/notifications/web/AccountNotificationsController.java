package ch.oliumbi.platform.notifications.web;

import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import ch.oliumbi.platform.notifications.api.NotificationPreferenceRequest;
import ch.oliumbi.platform.notifications.api.NotificationPreferenceResponse;
import ch.oliumbi.platform.notifications.api.NotificationResponse;
import ch.oliumbi.platform.notifications.data.NotificationRepository;
import ch.oliumbi.platform.notifications.service.NotificationAccess;
import ch.oliumbi.platform.notifications.service.NotificationPreferencesService;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/account")
@Transactional
public class AccountNotificationsController {

    private final IdentityAuthorization authorization;
    private final NotificationRepository notifications;
    private final NotificationPreferencesService preferences;

    public AccountNotificationsController(IdentityAuthorization authorization,
                                          NotificationRepository notifications,
                                          NotificationPreferencesService preferences) {
        this.authorization = authorization;
        this.notifications = notifications;
        this.preferences = preferences;
    }

    @GetMapping("/notifications")
    public NotificationResponse.ListResponse list(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        var actor = this.authorization.requireActor(authorization);
        var sites = NotificationAccess.visibleSites(actor.permissions());
        if (sites.isEmpty()) {
            return new NotificationResponse.ListResponse(List.of());
        }
        return new NotificationResponse.ListResponse(notifications
                .findTop100ByAccountIdAndSiteInOrderByCreatedAtDescIdDesc(actor.id(), sites).stream()
                .map(NotificationResponse::from)
                .toList());
    }

    @GetMapping("/notifications/summary")
    public Map<String, Long> summary(@RequestHeader(value = "Authorization", required = false) String authorization) {
        var actor = this.authorization.requireActor(authorization);
        var sites = NotificationAccess.visibleSites(actor.permissions());
        if (sites.isEmpty()) {
            return Map.of("unread", 0L);
        }
        return Map.of("unread", notifications.countByAccountIdAndSiteInAndReadAtIsNull(actor.id(), sites));
    }

    @PostMapping("/notifications/{id}/read")
    public ResponseEntity<Void> markRead(@RequestHeader(value = "Authorization", required = false) String authorization,
                                         @PathVariable UUID id) {
        var actor = this.authorization.requireActor(authorization);
        var sites = NotificationAccess.visibleSites(actor.permissions());
        if (!sites.isEmpty()) {
            notifications.markRead(id, actor.id(), sites, OffsetDateTime.now());
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/notifications/read-all")
    public ResponseEntity<Void> markAllRead(@RequestHeader(value = "Authorization", required = false) String authorization) {
        var actor = this.authorization.requireActor(authorization);
        var sites = NotificationAccess.visibleSites(actor.permissions());
        if (!sites.isEmpty()) {
            notifications.markAllRead(actor.id(), sites, OffsetDateTime.now());
        }
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/notification-preferences")
    public NotificationPreferenceResponse preferences(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(required = false) UUID accountId) {
        var actor = this.authorization.requireActor(authorization);
        return preferences.get(actor, accountId);
    }

    @PutMapping("/notification-preferences")
    public ResponseEntity<Void> setPreference(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody NotificationPreferenceRequest request) {
        var actor = this.authorization.requireActor(authorization);
        preferences.set(actor, request);
        return ResponseEntity.noContent().build();
    }
}
