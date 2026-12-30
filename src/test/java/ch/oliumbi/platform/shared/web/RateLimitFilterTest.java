package ch.oliumbi.platform.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RateLimitFilterTest {

    private static RateLimitFilter filter(boolean enabled, int login, int publicWrites, boolean trustForwarded) {
        return new RateLimitFilter(new RateLimitProperties(enabled, login, publicWrites, trustForwarded));
    }

    private static MockHttpServletRequest request(String method, String path, String remoteAddress) {
        var request = new MockHttpServletRequest(method, path);
        request.setRemoteAddr(remoteAddress);
        request.setAttribute(RequestIdFilter.REQUEST_ID_ATTRIBUTE, "req-1");
        return request;
    }

    @Test
    void limitsLoginAttemptsAndReturnsRateLimitEnvelope() throws Exception {
        var filter = filter(true, 2, 3, false);
        var chain = (FilterChain) (req, res) -> {};

        for (var i = 0; i < 2; i++) {
            var response = new MockHttpServletResponse();
            filter.doFilter(request("POST", "/api/v1/auth/sessions", "203.0.113.10"), response, chain);
            assertThat(response.getStatus()).isEqualTo(200);
        }
        var limited = new MockHttpServletResponse();
        filter.doFilter(request("POST", "/api/v1/auth/sessions", "203.0.113.10"), limited, chain);
        assertThat(limited.getStatus()).isEqualTo(429);
        assertThat(limited.getHeader("Retry-After")).isNotBlank();
        assertThat(limited.getContentAsString())
                .contains("\"code\":\"rate.limited\"")
                .contains("\"requestId\":\"req-1\"")
                .contains("\"retryAfterSeconds\"");

        var otherClient = new MockHttpServletResponse();
        filter.doFilter(request("POST", "/api/v1/auth/sessions", "203.0.113.11"), otherClient, chain);
        assertThat(otherClient.getStatus()).isEqualTo(200);
    }

    @Test
    void limitsPublicWritesButNotReadsAndKeepsBucketsSeparate() throws Exception {
        var filter = filter(true, 1, 1, false);
        var chain = (FilterChain) (req, res) -> {};

        var read = new MockHttpServletResponse();
        filter.doFilter(request("GET", "/api/v1/public/jublawoma/events", "203.0.113.20"), read, chain);
        assertThat(read.getStatus()).isEqualTo(200);

        var submit = new MockHttpServletResponse();
        filter.doFilter(request("POST", "/api/v1/public/unclet/inquiries", "203.0.113.20"), submit, chain);
        assertThat(submit.getStatus()).isEqualTo(200);

        var secondSubmit = new MockHttpServletResponse();
        filter.doFilter(request("POST", "/api/v1/public/unclet/inquiries", "203.0.113.20"), secondSubmit, chain);
        assertThat(secondSubmit.getStatus()).isEqualTo(429);
    }

    @Test
    void canBeDisabledForIntegrationTests() throws Exception {
        var filter = filter(false, 1, 1, false);
        var chain = (FilterChain) (req, res) -> {};
        for (var i = 0; i < 3; i++) {
            var response = new MockHttpServletResponse();
            filter.doFilter(request("POST", "/api/v1/auth/sessions", "203.0.113.30"), response, chain);
            assertThat(response.getStatus()).isEqualTo(200);
        }
    }

    @Test
    void onlyTrustsForwardedHeaderWhenExplicitlyEnabled() throws Exception {
        var untrusted = filter(true, 1, 10, false);
        var chain = (FilterChain) (req, res) -> {};
        for (var i = 0; i < 2; i++) {
            var request = request("POST", "/api/v1/auth/sessions", "203.0.113.40");
            request.addHeader("X-Forwarded-For", "198.51.100." + (i + 1));
            var response = new MockHttpServletResponse();
            untrusted.doFilter(request, response, chain);
            assertThat(response.getStatus()).isEqualTo(i == 0 ? 200 : 429);
        }

        var trusted = filter(true, 1, 10, true);
        var response = new MockHttpServletResponse();
        var request = request("POST", "/api/v1/auth/sessions", "203.0.113.40");
        request.addHeader("X-Forwarded-For", "198.51.100.1, 10.0.0.1");
        trusted.doFilter(request, response, chain);
        assertThat(response.getStatus()).isEqualTo(200);
        var sameClient = request("POST", "/api/v1/auth/sessions", "203.0.113.40");
        sameClient.addHeader("X-Forwarded-For", "198.51.100.1, 10.0.0.2");
        var throttled = new MockHttpServletResponse();
        trusted.doFilter(sameClient, throttled, chain);
        assertThat(throttled.getStatus()).isEqualTo(429);
        var differentForwarded = request("POST", "/api/v1/auth/sessions", "203.0.113.40");
        differentForwarded.addHeader("X-Forwarded-For", "198.51.100.2, 10.0.0.1");
        var other = new MockHttpServletResponse();
        trusted.doFilter(differentForwarded, other, chain);
        assertThat(other.getStatus()).isEqualTo(200);
    }
}
