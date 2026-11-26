package com.gov.ems.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Adds a correlation ID to every HTTP request so one failure can be traced
 * across controller/service/database log entries without logging secrets.
 */
@Component
@Slf4j
public class RequestCorrelationFilter extends OncePerRequestFilter {

    public static final String CORRELATION_ID = "correlationId";
    public static final String RESPONSE_HEADER = "X-Correlation-Id";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String correlationId = request.getHeader(RESPONSE_HEADER);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }

        long started = System.nanoTime();
        MDC.put(CORRELATION_ID, correlationId);
        request.setAttribute(CORRELATION_ID, correlationId);
        response.setHeader(RESPONSE_HEADER, correlationId);

        log.info("HTTP_REQUEST_START method={} uri={} query={} remote={}",
                request.getMethod(), request.getRequestURI(), safeQuery(request.getQueryString()),
                request.getRemoteAddr());

        try {
            filterChain.doFilter(request, response);
        } catch (Exception ex) {
            log.error("HTTP_REQUEST_FAILED method={} uri={} status={} exceptionType={} message={}",
                    request.getMethod(), request.getRequestURI(), response.getStatus(),
                    ex.getClass().getSimpleName(), ex.getMessage(), ex);
            throw ex;
        } finally {
            long durationMs = (System.nanoTime() - started) / 1_000_000;
            log.info("HTTP_REQUEST_END method={} uri={} status={} durationMs={}",
                    request.getMethod(), request.getRequestURI(), response.getStatus(), durationMs);
            MDC.remove(CORRELATION_ID);
        }
    }

    private String safeQuery(String query) {
        if (query == null || query.isBlank()) return "";
        // Do not put credential/token parameters into logs.
        return query.replaceAll("(?i)(token|access_token|refresh_token|password|secret|authorization)=[^&]*", "$1=[REDACTED]");
    }
}
