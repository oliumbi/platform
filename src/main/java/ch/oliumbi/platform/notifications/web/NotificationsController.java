package ch.oliumbi.platform.notifications.web;

import ch.oliumbi.platform.identity.api.AccountService;
import ch.oliumbi.platform.identity.api.SessionService;
import ch.oliumbi.platform.notifications.api.NotificationPreferenceRequest;
import ch.oliumbi.platform.notifications.api.NotificationPreferenceResponse;
import ch.oliumbi.platform.notifications.api.NotificationResponse;
import ch.oliumbi.platform.notifications.data.NotificationRepository;
import ch.oliumbi.platform.shared.web.ApiException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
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
public class NotificationsController {

    private static final List<String> SITES = List.of("jublawoma", "unclet", "zelglihof", "oliumbi");
    private static final Map<String, String> EVENT_SITES = Map.of(
            "zelglihof.inquiry", "zelglihof",
            "zelglihof.reservation", "zelglihof",
            "unclet.inquiry", "unclet",
            "jublawoma.donation", "jublawoma");

    private final SessionService sessions;
    private final NotificationRepository notifications;
    private final AccountService accounts;
    private final JdbcTemplate jdbc;

    public NotificationsController(SessionService sessions,
                                   NotificationRepository notifications,
                                   AccountService accounts,
                                   JdbcTemplate jdbc) {
        this.sessions = sessions;
        this.notifications = notifications;
        this.accounts = accounts;
        this.jdbc = jdbc;
    }

    @GetMapping("/notifications")
    public NotificationResponse.ListResponse list(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        var actor = sessions.validate(bearer(authorization));
        var sites = visibleSites(actor.permissions());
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
        var actor = sessions.validate(bearer(authorization));
        var sites = visibleSites(actor.permissions());
        if (sites.isEmpty()) {
            return Map.of("unread", 0L);
        }
        return Map.of("unread", notifications.countByAccountIdAndSiteInAndReadAtIsNull(actor.id(), sites));
    }

    @PostMapping("/notifications/{id}/read")
    public ResponseEntity<Void> markRead(@RequestHeader(value = "Authorization", required = false) String authorization,
                                         @PathVariable UUID id) {
        var actor = sessions.validate(bearer(authorization));
        var sites = visibleSites(actor.permissions());
        if (!sites.isEmpty()) {
            notifications.markRead(id, actor.id(), sites, OffsetDateTime.now());
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/notifications/read-all")
    public ResponseEntity<Void> markAllRead(@RequestHeader(value = "Authorization", required = false) String authorization) {
        var actor = sessions.validate(bearer(authorization));
        var sites = visibleSites(actor.permissions());
        if (!sites.isEmpty()) {
            notifications.markAllRead(actor.id(), sites, OffsetDateTime.now());
        }
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/notification-preferences")
    public NotificationPreferenceResponse preferences(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(required = false) UUID accountId) {
        var actor = sessions.validate(bearer(authorization));
        var target = accountId == null ? actor.id() : accountId;
        var targetPermissions = targetPermissions(actor, target);
        var allowedEvents = EVENT_SITES.entrySet().stream()
                .filter(entry -> canManage(targetPermissions, entry.getValue()))
                .map(Map.Entry::getKey)
                .sorted()
                .toList();
        var existing = new HashMap<String, boolean[]>();
        if (!allowedEvents.isEmpty()) {
            jdbc.query("select event, in_app, email from studio.account_notification where account_id = ?",
                    statement -> statement.setObject(1, target),
                    resultSet -> {
                        existing.put(resultSet.getString("event"),
                                new boolean[]{resultSet.getBoolean("in_app"), resultSet.getBoolean("email")});
                    });
        }
        var settings = new ArrayList<NotificationPreferenceResponse.Setting>();
        for (var event : allowedEvents) {
            var value = existing.getOrDefault(event, new boolean[]{true, true});
            settings.add(new NotificationPreferenceResponse.Setting(event, value[0], value[1]));
        }
        return new NotificationPreferenceResponse(settings);
    }

    @PutMapping("/notification-preferences")
    public ResponseEntity<Void> setPreference(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody NotificationPreferenceRequest request) {
        var actor = sessions.validate(bearer(authorization));
        if (request.event() == null || !EVENT_SITES.containsKey(request.event())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", "Unknown notification event");
        }
        var target = request.accountId() == null ? actor.id() : request.accountId();
        var targetPermissions = targetPermissions(actor, target);
        if (!canManage(targetPermissions, EVENT_SITES.get(request.event()))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "auth.forbidden", "Not authorized");
        }
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO studio.account_notification (account_id, event, in_app, email, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT (account_id, event)
                DO UPDATE SET in_app = excluded.in_app, email = excluded.email, updated_at = excluded.updated_at
                """, target, request.event(), request.inApp(), request.email(), now, now);
        return ResponseEntity.noContent().build();
    }

    private List<String> targetPermissions(ch.oliumbi.platform.identity.api.ActorResponse actor, UUID target) {
        if (target.equals(actor.id())) {
            return actor.permissions();
        }
        if (!actor.permissions().contains("studio.admin")) {
            throw new ApiException(HttpStatus.FORBIDDEN, "auth.forbidden", "Not authorized");
        }
        return accounts.permissionNames(target);
    }

    private static boolean canManage(List<String> permissions, String site) {
        return permissions.contains("studio.admin") || permissions.contains(site + ".manage");
    }

    private static List<String> visibleSites(List<String> permissions) {
        if (permissions.contains("studio.admin")) {
            return SITES;
        }
        return SITES.stream()
                .filter(site -> permissions.contains(site + ".manage"))
                .toList();
    }

    private static String bearer(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return null;
        }
        return authorization.substring("Bearer ".length()).trim();
    }
}
