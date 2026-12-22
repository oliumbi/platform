package ch.oliumbi.platform.analytics.web;

import ch.oliumbi.platform.analytics.api.AnalyticsViewRequest;
import ch.oliumbi.platform.analytics.service.AnalyticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/analytics")
public class PublicAnalyticsController {

    private final AnalyticsService analytics;

    public PublicAnalyticsController(AnalyticsService analytics) {
        this.analytics = analytics;
    }

    @PostMapping("/views")
    public ResponseEntity<Void> record(@RequestBody AnalyticsViewRequest request) {
        analytics.record(request.site(), request.route());
        return ResponseEntity.noContent().build();
    }
}
