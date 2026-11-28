package com.ecommerce.common.web;

import com.ecommerce.common.correlation.CorrelationIdConstants;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class ServletCorrelationIdFilterTest {

    private final ServletCorrelationIdFilter filter = new ServletCorrelationIdFilter();

    @Test
    void propagatesIncomingCorrelationIdAndClearsMdcAfterRequest() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(CorrelationIdConstants.HEADER_NAME, "trace-999");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> insideFilter = new AtomicReference<>();

        FilterChain chain = (req, res) -> insideFilter.set(MDC.get(CorrelationIdConstants.MDC_KEY));
        filter.doFilter(request, response, chain);

        assertThat(insideFilter.get()).isEqualTo("trace-999");
        assertThat(response.getHeader(CorrelationIdConstants.HEADER_NAME)).isEqualTo("trace-999");
        assertThat(MDC.get(CorrelationIdConstants.MDC_KEY)).isNull();
    }

    @Test
    void generatesCorrelationIdWhenHeaderIsMissing() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (req, res) -> { });

        assertThat(response.getHeader(CorrelationIdConstants.HEADER_NAME)).isNotBlank();
        assertThat(MDC.get(CorrelationIdConstants.MDC_KEY)).isNull();
    }
}
