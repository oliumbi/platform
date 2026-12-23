package ch.oliumbi.platform.shared.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * App-level limits for public API/login endpoints. Browser traffic is primarily
 * limited at the edge; direct public API clients get per-client limits here.
 * The key is remoteAddr unless the deployment explicitly trusts forwarded headers.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MS = 60_000;
    private static final int CLEANUP_THRESHOLD = 4096;

    private final RateLimitProperties properties;
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final AtomicLong requestCount = new AtomicLong();

    public RateLimitFilter(RateLimitProperties properties) {
        this.properties = properties;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (!properties.enabled()) {
            filterChain.doFilter(request, response);
            return;
        }
        var method = request.getMethod();
        var path = request.getRequestURI();
        Limit limit;
        if ("POST".equalsIgnoreCase(method) && "/api/v1/auth/sessions".equals(path)) {
            limit = new Limit("login", properties.loginPerMinute());
        } else if (!"GET".equalsIgnoreCase(method)
                && !"HEAD".equalsIgnoreCase(method)
                && !"OPTIONS".equalsIgnoreCase(method)
                && path.startsWith("/api/v1/public/")) {
            limit = new Limit("public-writes", properties.publicWritesPerMinute());
        } else {
            filterChain.doFilter(request, response);
            return;
        }
        var now = System.currentTimeMillis();
        cleanup(now);
        var decision = check(limit, clientKey(request), now);
        if (!decision.allowed()) {
            writeRateLimited(request, response, decision.retryAfterSeconds());
            return;
        }
        filterChain.doFilter(request, response);
    }

    private String clientKey(HttpServletRequest request) {
        if (properties.trustForwardedHeaders()) {
            var forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                var first = forwarded.split(",")[0].trim();
                if (!first.isEmpty() && first.length() <= 120) return first;
            }
        }
        var remote = request.getRemoteAddr();
        return remote == null || remote.isBlank() ? "unknown" : remote;
    }

    private Decision check(Limit limit, String client, long now) {
        var bucket = buckets.computeIfAbsent(limit.name() + ":" + client, key -> new Bucket(now));
        synchronized (bucket) {
            if (now - bucket.windowStart >= WINDOW_MS) {
                bucket.windowStart = now;
                bucket.count = 0;
            }
            if (bucket.count >= limit.max()) {
                var remaining = WINDOW_MS - (now - bucket.windowStart);
                var retryAfter = (int) Math.max(1, (remaining + 999) / 1000);
                return new Decision(false, retryAfter);
            }
            bucket.count++;
            return new Decision(true, 0);
        }
    }

    private void cleanup(long now) {
        if (requestCount.incrementAndGet() % 256 != 0 && buckets.size() <= CLEANUP_THRESHOLD) return;
        buckets.entrySet().removeIf(entry -> now - entry.getValue().windowStart >= WINDOW_MS * 2);
    }

    private void writeRateLimited(HttpServletRequest request, HttpServletResponse response, int retryAfterSeconds)
            throws IOException {
        var attribute = request.getAttribute(RequestIdFilter.REQUEST_ID_ATTRIBUTE);
        var requestId = attribute instanceof String value && !value.isBlank()
                ? value
                : UUID.randomUUID().toString();
        response.setStatus(429);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
        response.getWriter()
                .write("{\"error\":{\"code\":\"rate.limited\",\"message\":\"Too many requests\",\"requestId\":\""
                        + requestId + "\",\"fields\":[],\"details\":{\"retryAfterSeconds\":"
                        + retryAfterSeconds + "}}}");
    }

    private record Limit(String name, int max) {}

    private record Decision(boolean allowed, int retryAfterSeconds) {}

    private static final class Bucket {
        long windowStart;
        int count;

        Bucket(long windowStart) {
            this.windowStart = windowStart;
        }
    }
}
