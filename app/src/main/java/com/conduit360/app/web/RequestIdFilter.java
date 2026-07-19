package com.conduit360.app.web;

import com.conduit360.common.logging.Correlation;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Establishes a correlation id for every request: honors a sane inbound X-Request-Id or
 * generates a UUID, exposes it in the MDC under {@link Correlation#MDC_REQUEST_ID} for
 * structured logging, and echoes it on the response so callers can correlate. This is the
 * writer of the MDC key that AuditService reads.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Request-Id";

    private static final Pattern SANE_REQUEST_ID = Pattern.compile("^[A-Za-z0-9-]{1,64}$");

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String inbound = request.getHeader(HEADER);
        String requestId = (inbound != null && SANE_REQUEST_ID.matcher(inbound).matches())
            ? inbound
            : UUID.randomUUID().toString();
        MDC.put(Correlation.MDC_REQUEST_ID, requestId);
        response.setHeader(HEADER, requestId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(Correlation.MDC_REQUEST_ID);
        }
    }
}
