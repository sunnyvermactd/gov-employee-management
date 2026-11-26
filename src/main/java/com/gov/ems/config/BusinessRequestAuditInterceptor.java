package com.gov.ems.config;

import com.gov.ems.service.HttpAuditRecorder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/** Records business HTTP request metadata, including reads, without persisting credentials or payloads. */
@Component
@RequiredArgsConstructor
@Slf4j
public class BusinessRequestAuditInterceptor implements HandlerInterceptor {
    private static final String START_KEY = BusinessRequestAuditInterceptor.class.getName() + ".start";
    private final HttpAuditRecorder recorder;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (shouldAudit(request)) request.setAttribute(START_KEY, System.nanoTime());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception exception) {
        Object started = request.getAttribute(START_KEY);
        if (!(started instanceof Long start)) return;

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String actor = authentication != null && authentication.isAuthenticated()
                && !"anonymousUser".equals(authentication.getName())
                ? authentication.getName() : "ANONYMOUS";
        int status = exception != null && response.getStatus() < 400 ? 500 : response.getStatus();
        String correlation = (String) request.getAttribute(RequestCorrelationFilter.CORRELATION_ID);
        long durationMs = Math.max(0, (System.nanoTime() - start) / 1_000_000L);
        try {
            // No request body, no query string, and no cookies or authorization headers are stored.
            recorder.record(request.getMethod(), safePath(request.getRequestURI()), status, actor,
                    request.getRemoteAddr(), request.getHeader("User-Agent"), correlation, durationMs);
        } catch (RuntimeException failure) {
            log.error("HTTP_AUDIT_RECORD_FAILED method={} path={} status={}",
                    request.getMethod(), request.getRequestURI(), status, failure);
        }
    }

    private static String safePath(String path) {
        if (path == null) return "";
        String lower = path.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains("/reset-password/") || lower.contains("/verify-token/")
                || lower.contains("/activation/") || lower.contains("/magic-link/")
                || lower.contains("/password-reset/")) {
            return "/[SENSITIVE_PATH_REDACTED]";
        }
        return path;
    }

    static boolean shouldAudit(HttpServletRequest request) {
        String method = request.getMethod();
        if (!"GET".equals(method) && !"POST".equals(method) && !"PUT".equals(method)
                && !"PATCH".equals(method) && !"DELETE".equals(method)) return false;
        String path = request.getRequestURI();
        if (path == null) return false;
        // Only application screens/APIs. Excludes static assets, health checks, and diagnostic endpoints.
        return path.startsWith("/admin/") || path.startsWith("/employees")
                || path.startsWith("/api/") || path.startsWith("/transfers")
                || path.startsWith("/leaves") || path.startsWith("/dashboard")
                || path.startsWith("/reports") || path.startsWith("/OFFICE_ADMIN_APPROVER")
                || path.startsWith("/salary") || path.startsWith("/signup")
                || path.startsWith("/signin") || path.startsWith("/forgot-password")
                || path.equals("/logout");
    }
}
