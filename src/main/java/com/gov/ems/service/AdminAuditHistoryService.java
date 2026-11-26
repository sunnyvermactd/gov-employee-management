package com.gov.ems.service;

import com.gov.ems.auth.entity.AuthAuditEvent;
import com.gov.ems.auth.repository.AuthAuditEventRepository;
import com.gov.ems.entity.AuditLog;
import com.gov.ems.entity.HttpAuditEvent;
import com.gov.ems.repository.AuditLogRepository;
import com.gov.ems.repository.HttpAuditEventRepository;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** Super Admin reporting over independent business, authentication, and HTTP audit databases. */
@Service
@RequiredArgsConstructor
public class AdminAuditHistoryService {
    private final AuditLogRepository auditLogs;
    private final AuthAuditEventRepository authEvents;
    private final HttpAuditEventRepository httpEvents;

    public static final int DEFAULT_SIZE = 25;
    public static final int EXPORT_MAX_ROWS = 10000;
    private static final int MAX_PAGE = 199; // prevents unbounded cross-database materialization
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    @Getter
    @AllArgsConstructor
    public static class Filter {
        private final String source;
        private final String performedBy;
        private final String action;
        private final String module;
        private final String outcome;
        private final String keyword;
        private final Long entityId;
        private final LocalDateTime from;
        private final LocalDateTime to;
    }

    @Getter
    @AllArgsConstructor
    public static class Row {
        private final String source;
        private final Long id;
        private final LocalDateTime happenedAt;
        private final String module;
        private final String action;
        private final String performedBy;
        private final Long entityId;
        private final String outcome;
        private final String description;
        private final String oldValue;
        private final String newValue;
        private final String ipAddress;
        private final String userAgent;
        private final String correlationId;
        private final Long durationMs;
    }

    @Getter
    @AllArgsConstructor
    public static class Results {
        private final List<Row> records;
        private final long total;
        private final int page;
        private final int size;
        private final int totalPages;
        private final long applicationCount;
        private final long authenticationCount;
        private final long requestCount;
    }

    public Results search(Filter filter, int pageNumber, int pageSize) {
        int page = Math.max(0, Math.min(MAX_PAGE, pageNumber));
        int size = pageSize == 50 || pageSize == 100 ? pageSize : DEFAULT_SIZE;
        String source = source(filter);
        Specification<AuditLog> appSpec = applicationSpec(filter);
        Specification<AuthAuditEvent> authSpec = authenticationSpec(filter);
        Specification<HttpAuditEvent> httpSpec = httpSpec(filter);

        long applicationCount = includes(source, "APPLICATION") ? auditLogs.count(appSpec) : 0;
        long authenticationCount = includes(source, "AUTHENTICATION") ? authEvents.count(authSpec) : 0;
        long requestCount = includes(source, "REQUEST") ? httpEvents.count(httpSpec) : 0;
        long total = applicationCount + authenticationCount + requestCount;
        int totalPages = total == 0 ? 0 : (int) Math.min(Integer.MAX_VALUE, (total + size - 1L) / size);
        List<Row> rows;

        if ("APPLICATION".equals(source)) {
            rows = auditLogs.findAll(appSpec, PageRequest.of(page, size, NEWEST_FIRST))
                    .stream().map(this::fromApp).toList();
        } else if ("AUTHENTICATION".equals(source)) {
            rows = authEvents.findAll(authSpec, PageRequest.of(page, size, NEWEST_FIRST))
                    .stream().map(this::fromAuth).toList();
        } else if ("REQUEST".equals(source)) {
            rows = httpEvents.findAll(httpSpec, PageRequest.of(page, size, NEWEST_FIRST))
                    .stream().map(this::fromHttp).toList();
        } else {
            // Sources reside in different PostgreSQL databases. Fetch only enough from each
            // source to merge the requested page; never load entire audit tables into memory.
            int through = (page + 1) * size;
            List<Row> merged = loadMerged(appSpec, authSpec, httpSpec, through);
            int fromIndex = Math.min(page * size, merged.size());
            rows = List.copyOf(merged.subList(fromIndex, Math.min(fromIndex + size, merged.size())));
        }
        return new Results(rows, total, page, size, totalPages,
                applicationCount, authenticationCount, requestCount);
    }

    public List<Row> export(Filter filter) {
        String source = source(filter);
        Specification<AuditLog> a = applicationSpec(filter);
        Specification<AuthAuditEvent> b = authenticationSpec(filter);
        Specification<HttpAuditEvent> c = httpSpec(filter);
        int limit = EXPORT_MAX_ROWS;
        if ("APPLICATION".equals(source)) {
            return auditLogs.findAll(a, PageRequest.of(0, limit, NEWEST_FIRST)).stream()
                    .map(this::fromApp).toList();
        }
        if ("AUTHENTICATION".equals(source)) {
            return authEvents.findAll(b, PageRequest.of(0, limit, NEWEST_FIRST)).stream()
                    .map(this::fromAuth).toList();
        }
        if ("REQUEST".equals(source)) {
            return httpEvents.findAll(c, PageRequest.of(0, limit, NEWEST_FIRST)).stream()
                    .map(this::fromHttp).toList();
        }
        return loadMerged(a, b, c, limit);
    }

    private List<Row> loadMerged(Specification<AuditLog> appSpec,
                                 Specification<AuthAuditEvent> authSpec,
                                 Specification<HttpAuditEvent> httpSpec, int max) {
        // Fetching only the first N from each source is sufficient for the first N of their union.
        var first = PageRequest.of(0, max, NEWEST_FIRST);
        List<Row> result = Stream.of(
                auditLogs.findAll(appSpec, first).stream().map(this::fromApp),
                authEvents.findAll(authSpec, first).stream().map(this::fromAuth),
                httpEvents.findAll(httpSpec, first).stream().map(this::fromHttp))
                .flatMap(stream -> stream)
                .sorted(Comparator.comparing(Row::getHappenedAt,
                                Comparator.nullsLast(Comparator.<LocalDateTime>reverseOrder()))
                        .thenComparing(Row::getSource)
                        .thenComparing(Row::getId, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(max).toList();
        return result;
    }

    private Row fromApp(AuditLog a) {
        return new Row("APPLICATION", a.getId(), a.getCreatedAt(), nonnull(a.getModule()),
                a.getAction() == null ? "" : a.getAction().name(), nonnull(a.getPerformedBy()),
                a.getEntityId(), "", safe(a.getDescription()), protectedChange(a.getModule(), a.getOldValue()),
                protectedChange(a.getModule(), a.getNewValue()), "", "", "", null);
    }

    private Row fromAuth(AuthAuditEvent a) {
        return new Row("AUTHENTICATION", a.getId(), a.getCreatedAt(), "AUTH",
                nonnull(a.getEventType()), nonnull(a.getEmail()), a.getAccountId(),
                nonnull(a.getStatus()), safe(a.getReason()), "", "", nonnull(a.getIpAddress()),
                safe(a.getUserAgent()), nonnull(a.getCorrelationId()), null);
    }

    private Row fromHttp(HttpAuditEvent a) {
        return new Row("REQUEST", a.getId(), a.getCreatedAt(), "HTTP",
                nonnull(a.getHttpMethod()), nonnull(a.getPerformedBy()), null,
                Integer.toString(a.getResponseStatus()), safe(a.getRequestPath()), "", "",
                nonnull(a.getIpAddress()), safe(a.getUserAgent()), nonnull(a.getCorrelationId()),
                a.getDurationMs());
    }

    private static String nonnull(String text) { return text == null ? "" : text; }
    private static String safe(String text) { return text == null ? "" : text; }
    private static String protectedChange(String module, String value) {
        if (value == null) return "";
        // Never render unstructured legacy identity snapshots to the browser or CSV.
        if (module != null && module.toUpperCase(Locale.ROOT).contains("IDENTITY"))
            return "[IDENTITY VALUES REDACTED]";
        // Hide known secret keys in legacy key=value and JSON-like change payloads.
        return value.replaceAll(
                "(?i)((?:\\\"|')?(?:password|passwordHash|token|secret|otp|pan|pran|gpf|aadhaar|aadhar|authorization)(?:\\\"|')?\\s*[:=]\\s*(?:\\\"|')?)[^\\s,;\\\"'}]+",
                "$1[REDACTED]");
    }

    private static String source(Filter filter) {
        String value = filter.getSource() == null ? "ALL" : filter.getSource().toUpperCase(Locale.ROOT);
        return switch (value) {
            case "APPLICATION", "AUTHENTICATION", "REQUEST" -> value;
            default -> "ALL";
        };
    }
    private static boolean includes(String source, String expected) {
        return "ALL".equals(source) || expected.equals(source);
    }
    private static boolean filled(String text) { return text != null && !text.isBlank(); }
    private static String like(String text) { return "%" + text.trim().toLowerCase(Locale.ROOT) + "%"; }

    private Specification<AuditLog> applicationSpec(Filter f) {
        return (root, query, cb) -> {
            List<Predicate> parts = new ArrayList<>();
            if (filled(f.getOutcome())) parts.add(cb.disjunction()); // app events have no outcome column
            timeFilters(parts, cb, root, f);
            if (f.getEntityId() != null) parts.add(cb.equal(root.get("entityId"), f.getEntityId()));
            if (filled(f.getPerformedBy())) parts.add(cb.like(cb.lower(root.get("performedBy")), like(f.getPerformedBy())));
            if (filled(f.getAction())) parts.add(cb.like(cb.lower(root.get("action").as(String.class)), like(f.getAction())));
            if (filled(f.getModule())) parts.add(cb.like(cb.lower(root.get("module")), like(f.getModule())));
            if (filled(f.getKeyword())) {
                String q = like(f.getKeyword());
                parts.add(cb.or(cb.like(cb.lower(root.get("description")), q),
                        cb.like(cb.lower(root.get("module")), q),
                        cb.like(cb.lower(root.get("performedBy")), q),
                        cb.like(cb.lower(root.get("action").as(String.class)), q)));
            }
            return cb.and(parts.toArray(Predicate[]::new));
        };
    }

    private Specification<AuthAuditEvent> authenticationSpec(Filter f) {
        return (root, query, cb) -> {
            List<Predicate> parts = new ArrayList<>();
            timeFilters(parts, cb, root, f);
            if (filled(f.getModule()) && !"AUTH".contains(f.getModule().trim().toUpperCase(Locale.ROOT)))
                parts.add(cb.disjunction());
            if (f.getEntityId() != null) parts.add(cb.equal(root.get("accountId"), f.getEntityId()));
            if (filled(f.getPerformedBy())) parts.add(cb.like(cb.lower(root.get("email")), like(f.getPerformedBy())));
            if (filled(f.getAction())) parts.add(cb.like(cb.lower(root.get("eventType")), like(f.getAction())));
            if (filled(f.getOutcome())) parts.add(cb.like(cb.lower(root.get("status")), like(f.getOutcome())));
            if (filled(f.getKeyword())) {
                String q = like(f.getKeyword());
                parts.add(cb.or(cb.like(cb.lower(root.get("email")), q),
                        cb.like(cb.lower(root.get("reason")), q),
                        cb.like(cb.lower(root.get("eventType")), q),
                        cb.like(cb.lower(root.get("ipAddress")), q),
                        cb.like(cb.lower(root.get("correlationId")), q)));
            }
            return cb.and(parts.toArray(Predicate[]::new));
        };
    }

    private Specification<HttpAuditEvent> httpSpec(Filter f) {
        return (root, query, cb) -> {
            List<Predicate> parts = new ArrayList<>();
            timeFilters(parts, cb, root, f);
            if (filled(f.getModule()) && !"HTTP".contains(f.getModule().trim().toUpperCase(Locale.ROOT)))
                parts.add(cb.disjunction());
            if (f.getEntityId() != null) parts.add(cb.disjunction());
            if (filled(f.getPerformedBy())) parts.add(cb.like(cb.lower(root.get("performedBy")), like(f.getPerformedBy())));
            if (filled(f.getAction())) parts.add(cb.like(cb.lower(root.get("httpMethod")), like(f.getAction())));
            if (filled(f.getOutcome())) parts.add(cb.like(root.get("responseStatus").as(String.class), like(f.getOutcome())));
            if (filled(f.getKeyword())) {
                String q = like(f.getKeyword());
                parts.add(cb.or(cb.like(cb.lower(root.get("performedBy")), q),
                        cb.like(cb.lower(root.get("requestPath")), q),
                        cb.like(cb.lower(root.get("httpMethod")), q),
                        cb.like(cb.lower(root.get("ipAddress")), q),
                        cb.like(cb.lower(root.get("correlationId")), q)));
            }
            return cb.and(parts.toArray(Predicate[]::new));
        };
    }

    private <T> void timeFilters(List<Predicate> parts, CriteriaBuilder cb, Root<T> root, Filter f) {
        if (f.getFrom() != null) parts.add(cb.greaterThanOrEqualTo(root.get("createdAt"), f.getFrom()));
        if (f.getTo() != null) parts.add(cb.lessThanOrEqualTo(root.get("createdAt"), f.getTo()));
    }
}
