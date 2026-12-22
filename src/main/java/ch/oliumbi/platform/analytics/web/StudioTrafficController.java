package ch.oliumbi.platform.analytics.web;

import ch.oliumbi.platform.analytics.service.AnalyticsService;
import ch.oliumbi.platform.identity.api.IdentityAuthorization;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/studio/traffic")
public class StudioTrafficController {

    private final AnalyticsService analytics;
    private final IdentityAuthorization authorization;

    public StudioTrafficController(AnalyticsService analytics, IdentityAuthorization authorization) {
        this.analytics = analytics;
        this.authorization = authorization;
    }

    @GetMapping
    public AnalyticsService.TrafficSummary traffic(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam String site,
            @RequestParam(defaultValue = "30") int days) {
        this.authorization.requireManager(authorization, site);
        return analytics.summary(site, days, 5);
    }
}
