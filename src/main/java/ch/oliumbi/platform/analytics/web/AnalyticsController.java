package ch.oliumbi.platform.analytics.web;

import ch.oliumbi.platform.analytics.api.AnalyticsViewRequest;
import ch.oliumbi.platform.analytics.service.AnalyticsService;
import ch.oliumbi.platform.identity.api.SessionService;
import ch.oliumbi.platform.shared.web.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class AnalyticsController {

    private final AnalyticsService analytics;
    private final SessionService sessions;

    public AnalyticsController(AnalyticsService analytics, SessionService sessions) {
        this.analytics = analytics;
        this.sessions = sessions;
    }

    @PostMapping("/public/analytics/views")
    public ResponseEntity<Void> record(@RequestBody AnalyticsViewRequest request) {
        analytics.record(request.site(), request.route());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/admin/traffic")
    public AnalyticsService.TrafficSummary traffic(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam String site,
            @RequestParam(defaultValue = "30") int days) {
        var actor = sessions.validate(bearer(authorization));
        if (!canManage(actor.permissions(), site)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "auth.forbidden", "Not authorized");
        }
        return analytics.summary(site, days, 5);
    }

    private static boolean canManage(java.util.List<String> permissions, String site) {
        return permissions.contains("studio.admin") || permissions.contains(site + ".manage");
    }

    private static String bearer(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return null;
        }
        return authorization.substring("Bearer ".length()).trim();
    }
}
