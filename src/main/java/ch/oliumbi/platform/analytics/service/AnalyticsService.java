package ch.oliumbi.platform.analytics.service;

import ch.oliumbi.platform.shared.web.ApiException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class AnalyticsService {

    private static final Logger log = LoggerFactory.getLogger(AnalyticsService.class);
    private static final Set<String> SITES = Set.of("jublawoma", "unclet", "zelglihof", "oliumbi");
    private static final String OTHER_ROUTE = "other";
    private static final int MAX_ROUTE_LENGTH = 120;
    private static final long FAILURE_LOG_INTERVAL_MS = 60_000;
    // Mirror of each site's generated route ids: unknown or blank route
    // values collapse into "other" exactly like the former web normalizer.
    private static final Map<String, Set<String>> SITE_ROUTES = Map.of(
            "jublawoma",
            Set.of(
                    "__root__",
                    "/",
                    "/about",
                    "/donations",
                    "/events",
                    "/join",
                    "/legal",
                    "/privacy",
                    "/sitemap.xml",
                    "/documents/$slot",
                    "/stories/",
                    "/stories/$slug",
                    "/api/analytics/view",
                    "/api/assets/$id"),
            "unclet",
            Set.of(
                    "__root__",
                    "/",
                    "/about",
                    "/inquiry",
                    "/legal",
                    "/privacy",
                    "/review",
                    "/services",
                    "/sitemap.xml",
                    "/terms",
                    "/showcases/",
                    "/showcases/$slug",
                    "/api/analytics/view",
                    "/api/assets/$id"),
            "zelglihof",
            Set.of(
                    "__root__",
                    "/",
                    "/about",
                    "/contact",
                    "/crops",
                    "/legal",
                    "/privacy",
                    "/sitemap.xml",
                    "/terms",
                    "/latest/",
                    "/latest/$slug",
                    "/products/",
                    "/products/$productId",
                    "/api/analytics/view",
                    "/api/assets/$id",
                    "/newsletter/confirm/$token",
                    "/newsletter/unsubscribe/$token",
                    "/api/newsletter/unsubscribe/$token"),
            "oliumbi",
            Set.of("__root__", "/", "/api/analytics/view"));

    private final JdbcTemplate jdbc;
    private final AtomicLong lastFailureLoggedAt = new AtomicLong();

    public AnalyticsService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void record(String site, String route) {
        validateSite(site);
        if (route == null || route.length() > MAX_ROUTE_LENGTH) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", "Invalid route");
        }
        var normalized = normalizeRoute(site, route);
        try {
            // Daily view counts are an upsert aggregate; PostgreSQL handles the
            // conflict atomically without a read-modify-write race.
            jdbc.update("""
                    INSERT INTO analytics.view_daily (site, day, route, views)
                    VALUES (?, current_date, ?, 1)
                    ON CONFLICT (site, day, route)
                    DO UPDATE SET views = analytics.view_daily.views + 1
                    """, site, normalized);
        } catch (DataAccessException exception) {
            logFailure(exception);
        }
    }

    static String normalizeRoute(String site, String route) {
        var allowed = SITE_ROUTES.get(site);
        return route != null && allowed != null && allowed.contains(route) ? route : OTHER_ROUTE;
    }

    private void logFailure(DataAccessException exception) {
        var now = System.currentTimeMillis();
        var previous = lastFailureLoggedAt.get();
        if (now - previous >= FAILURE_LOG_INTERVAL_MS && lastFailureLoggedAt.compareAndSet(previous, now)) {
            log.error("analytics view not recorded", exception);
        }
    }

    public TrafficSummary summary(String site, int days, int topRoutes) {
        validateSite(site);
        var windowDays = clampDays(days);
        var limit = clampTopRoutes(topRoutes);

        // Traffic reporting uses generate_series to zero-fill days and PostgreSQL
        // interval arithmetic for the previous window; this read model stays SQL.
        var filledDays = jdbc.query(
                """
                SELECT to_char(series.day, 'YYYY-MM-DD') AS day,
                       coalesce(sum(v.views), 0)::int AS views
                FROM generate_series(
                    current_date - (? * interval '1 day'),
                    current_date,
                    interval '1 day'
                ) AS series(day)
                LEFT JOIN analytics.view_daily v
                    ON v.site = ? AND v.day = series.day
                GROUP BY series.day
                ORDER BY series.day
                """,
                (resultSet, row) -> new TrafficDay(resultSet.getString("day"), resultSet.getInt("views")),
                windowDays - 1,
                site);

        var previousTotal = jdbc.queryForObject("""
                SELECT coalesce(sum(views), 0)::int
                FROM analytics.view_daily
                WHERE site = ?
                  AND day >= current_date - (? * interval '1 day')
                  AND day < current_date - (? * interval '1 day')
                """, Integer.class, site, windowDays * 2 - 1, windowDays - 1);

        var routeRows = jdbc.query(
                """
                SELECT route, sum(views)::int AS views
                FROM analytics.view_daily
                WHERE site = ? AND day >= current_date - (? * interval '1 day')
                GROUP BY route
                ORDER BY sum(views) DESC
                """,
                (resultSet, row) -> new TrafficRoute(resultSet.getString("route"), resultSet.getInt("views")),
                site,
                windowDays - 1);

        return summarize(filledDays, routeRows, previousTotal, limit);
    }

    static int clampDays(int days) {
        return Math.max(1, Math.min(days, 365));
    }

    static int clampTopRoutes(int topRoutes) {
        return Math.max(1, topRoutes);
    }

    static TrafficSummary summarize(
            List<TrafficDay> filledDays, List<TrafficRoute> routeRows, int previousTotal, int limit) {
        var routes = routeRows.stream().limit(limit).toList();
        var rest = routeRows.stream().skip(limit).toList();
        TrafficRemaining remaining = rest.isEmpty()
                ? null
                : new TrafficRemaining(
                        rest.size(), rest.stream().mapToInt(TrafficRoute::views).sum());
        var total = filledDays.stream().mapToInt(TrafficDay::views).sum();
        TrafficDay peak = null;
        for (var day : filledDays) {
            if (day.views() > 0 && (peak == null || day.views() > peak.views())) {
                peak = day;
            }
        }
        var today =
                filledDays.isEmpty() ? 0 : filledDays.get(filledDays.size() - 1).views();
        var last7Start = Math.max(0, filledDays.size() - 7);
        var last7 = filledDays.subList(last7Start, filledDays.size()).stream()
                .mapToInt(TrafficDay::views)
                .sum();
        return new TrafficSummary(total, filledDays, routes, remaining, today, last7, previousTotal, peak);
    }

    private static void validateSite(String site) {
        if (site == null || !SITES.contains(site)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", "Invalid site");
        }
    }

    public record TrafficDay(String day, int views) {}

    public record TrafficRoute(String route, int views) {}

    public record TrafficRemaining(int routes, int views) {}

    public record TrafficSummary(
            int total,
            List<TrafficDay> days,
            List<TrafficRoute> routes,
            TrafficRemaining remaining,
            int today,
            int last7,
            int previousTotal,
            TrafficDay peak) {}
}
