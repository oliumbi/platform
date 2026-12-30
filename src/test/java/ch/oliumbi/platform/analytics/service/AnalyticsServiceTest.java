package ch.oliumbi.platform.analytics.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import ch.oliumbi.platform.analytics.service.AnalyticsService.TrafficDay;
import ch.oliumbi.platform.analytics.service.AnalyticsService.TrafficRemaining;
import ch.oliumbi.platform.analytics.service.AnalyticsService.TrafficRoute;
import ch.oliumbi.platform.analytics.service.AnalyticsService.TrafficSummary;
import ch.oliumbi.platform.shared.web.ApiException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

class AnalyticsServiceTest {

    private final AnalyticsService service = new AnalyticsService(mock(JdbcTemplate.class));

    @Test
    void clampsDaysAndTopRouteLimits() {
        assertThat(AnalyticsService.clampDays(-5)).isEqualTo(1);
        assertThat(AnalyticsService.clampDays(0)).isEqualTo(1);
        assertThat(AnalyticsService.clampDays(30)).isEqualTo(30);
        assertThat(AnalyticsService.clampDays(365)).isEqualTo(365);
        assertThat(AnalyticsService.clampDays(1000)).isEqualTo(365);
        assertThat(AnalyticsService.clampTopRoutes(-1)).isEqualTo(1);
        assertThat(AnalyticsService.clampTopRoutes(1)).isEqualTo(1);
        assertThat(AnalyticsService.clampTopRoutes(5)).isEqualTo(5);
    }

    @Test
    void rejectsUnknownSitesAndInvalidRoutesBeforeTouchingTheDatabase() {
        assertThatThrownBy(() -> service.record("bad", "/")).isInstanceOfSatisfying(ApiException.class, exception -> {
            assertThat(exception.status()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(exception.code()).isEqualTo("validation.failed");
        });
        assertThatThrownBy(() -> service.record(null, "/")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.record("jublawoma", "x".repeat(121))).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> service.record("jublawoma", null)).isInstanceOf(ApiException.class);
        assertThat(AnalyticsService.normalizeRoute("jublawoma", " ")).isEqualTo("other");
        assertThat(AnalyticsService.normalizeRoute("jublawoma", "/arbitrary/path"))
                .isEqualTo("other");
        assertThat(AnalyticsService.normalizeRoute("jublawoma", "/events")).isEqualTo("/events");
        assertThat(AnalyticsService.normalizeRoute("zelglihof", "/products/$productId"))
                .isEqualTo("/products/$productId");
        assertThatThrownBy(() -> service.summary("bad", 30, 5))
                .isInstanceOfSatisfying(ApiException.class, exception -> {
                    assertThat(exception.status()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(exception.code()).isEqualTo("validation.failed");
                });
    }

    @Test
    void summarizesEmptyTrafficWithoutPeakOrRemainingRoutes() {
        var summary = AnalyticsService.summarize(List.of(), List.of(), 0, 5);

        assertThat(summary.total()).isZero();
        assertThat(summary.today()).isZero();
        assertThat(summary.last7()).isZero();
        assertThat(summary.previousTotal()).isZero();
        assertThat(summary.peak()).isNull();
        assertThat(summary.remaining()).isNull();
        assertThat(summary.routes()).isEmpty();
    }

    @Test
    void summarizesDaysPeakLastWeekAndRemainingRoutes() {
        var days = List.of(
                new TrafficDay("2026-01-01", 2),
                new TrafficDay("2026-01-02", 0),
                new TrafficDay("2026-01-03", 7),
                new TrafficDay("2026-01-04", 1),
                new TrafficDay("2026-01-05", 3),
                new TrafficDay("2026-01-06", 4),
                new TrafficDay("2026-01-07", 5),
                new TrafficDay("2026-01-08", 6));
        var routes = List.of(
                new TrafficRoute("/events", 20), new TrafficRoute("/stories", 10), new TrafficRoute("/home", 5));

        var summary = AnalyticsService.summarize(days, routes, 11, 1);

        assertThat(summary.total()).isEqualTo(28);
        assertThat(summary.today()).isEqualTo(6);
        assertThat(summary.last7()).isEqualTo(26);
        assertThat(summary.previousTotal()).isEqualTo(11);
        assertThat(summary.peak()).isEqualTo(new TrafficDay("2026-01-03", 7));
        assertThat(summary.routes()).containsExactly(new TrafficRoute("/events", 20));
        assertThat(summary.remaining()).isEqualTo(new TrafficRemaining(2, 15));
    }

    @Test
    void keepsAllRoutesWhenTheyFitWithinTheLimit() {
        var days = List.of(new TrafficDay("2026-01-08", 0));
        var routes = List.of(new TrafficRoute("/events", 3), new TrafficRoute("/stories", 1));

        TrafficSummary summary = AnalyticsService.summarize(days, routes, 0, 5);

        assertThat(summary.routes()).hasSize(2);
        assertThat(summary.remaining()).isNull();
        assertThat(summary.peak()).isNull();
        assertThat(summary.last7()).isZero();
    }
}
