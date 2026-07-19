package com.conduit360.app.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Bridge for the HTTP QUERY method (RFC 10008): safe, idempotent, cacheable, body carries
 * the query. The platform standardizes on QUERY for complex read endpoints.
 *
 * <p>Why this filter exists: the locked baseline (Spring Framework 7 / Boot 4.1) has no
 * RequestMethod.QUERY and no HttpMethod.QUERY constant, and DispatcherServlet only
 * dispatches the enum methods. An inbound QUERY request is therefore re-dispatched as
 * POST to the same handler, with the original method preserved on the request attribute
 * and echoed on the response, until a future baseline gains first-class support. Do not
 * attempt RequestMethod.valueOf("QUERY"): RequestMethod is an enum and it will throw.</p>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class QueryMethodFilter extends OncePerRequestFilter {

    public static final String QUERY_METHOD = "QUERY";
    public static final String ORIGINAL_METHOD_HEADER = "X-Original-Method";
    public static final String ORIGINAL_METHOD_ATTRIBUTE = "conduit360.originalMethod";

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (!QUERY_METHOD.equals(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }
        request.setAttribute(ORIGINAL_METHOD_ATTRIBUTE, QUERY_METHOD);
        response.setHeader(ORIGINAL_METHOD_HEADER, QUERY_METHOD);
        HttpServletRequest asPost = new HttpServletRequestWrapper(request) {
            @Override
            public String getMethod() {
                return "POST";
            }
        };
        filterChain.doFilter(asPost, response);
    }
}
