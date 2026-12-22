package ch.oliumbi.platform.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestIdFilterTest {

    private final RequestIdFilter filter = new RequestIdFilter();

    @Test
    void keepsSafeClientRequestIdAndRejectsUnsafeValues() throws Exception {
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        request.addHeader(RequestIdFilter.REQUEST_ID_HEADER, "client-request_1");
        FilterChain chain = (req, res) -> {};

        filter.doFilter(request, response, chain);
        assertThat(response.getHeader(RequestIdFilter.REQUEST_ID_HEADER)).isEqualTo("client-request_1");
        assertThat(request.getAttribute(RequestIdFilter.REQUEST_ID_ATTRIBUTE)).isEqualTo("client-request_1");

        for (var unsafe : new String[] {"bad\r\nheader", "has space", "x".repeat(121)}) {
            var unsafeRequest = new MockHttpServletRequest();
            unsafeRequest.addHeader(RequestIdFilter.REQUEST_ID_HEADER, unsafe);
            var unsafeResponse = new MockHttpServletResponse();
            filter.doFilter(unsafeRequest, unsafeResponse, chain);
            assertThat(unsafeResponse.getHeader(RequestIdFilter.REQUEST_ID_HEADER))
                    .isNotEqualTo(unsafe)
                    .matches("[0-9a-f-]{36}");
        }
    }
}
