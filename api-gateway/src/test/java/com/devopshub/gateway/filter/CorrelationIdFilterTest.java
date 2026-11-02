package com.devopshub.gateway.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * Unit Test: CorrelationIdFilter request tagging and response header propagation.
 */
class CorrelationIdFilterTest {

    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    @Test
    @DisplayName("Should generate a new UUID correlation ID when header is missing")
    void shouldGenerateCorrelationId_WhenMissing() throws ServletException, IOException {
        // GIVEN
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain filterChain = mock(FilterChain.class);

        // WHEN
        filter.doFilter(request, response, filterChain);

        // THEN
        String generatedId = response.getHeader(CorrelationIdFilter.CORRELATION_ID_HEADER);
        assertThat(generatedId).isNotNull().isNotBlank();
        verify(filterChain, times(1)).doFilter(request, response);
    }

    @Test
    @DisplayName("Should preserve and propagate incoming correlation ID when present")
    void shouldPreserveExistingCorrelationId_WhenPresent() throws ServletException, IOException {
        // GIVEN
        String existingId = "custom-req-trace-98765";
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(CorrelationIdFilter.CORRELATION_ID_HEADER, existingId);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain filterChain = mock(FilterChain.class);

        // WHEN
        filter.doFilter(request, response, filterChain);

        // THEN
        String propagatedId = response.getHeader(CorrelationIdFilter.CORRELATION_ID_HEADER);
        assertThat(propagatedId).isEqualTo(existingId);
        verify(filterChain, times(1)).doFilter(request, response);
    }
}

