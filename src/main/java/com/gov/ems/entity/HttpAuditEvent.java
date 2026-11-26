package com.gov.ems.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/** Metadata-only audit of HTTP business requests; never stores request bodies or query strings. */
@Entity
@Table(name = "http_audit_events", indexes = {
        @Index(name = "idx_http_audit_created", columnList = "created_at"),
        @Index(name = "idx_http_audit_actor", columnList = "performed_by"),
        @Index(name = "idx_http_audit_method", columnList = "http_method")
})
@Getter
@Setter
public class HttpAuditEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "http_method", nullable = false, length = 10)
    private String httpMethod;

    @Column(name = "request_path", nullable = false, length = 500)
    private String requestPath;

    @Column(name = "response_status", nullable = false)
    private int responseStatus;

    @Column(name = "performed_by", length = 150)
    private String performedBy;

    @Column(name = "ip_address", length = 100)
    private String ipAddress;

    @Column(name = "user_agent", length = 500)
    private String userAgent;

    @Column(name = "correlation_id", length = 100)
    private String correlationId;

    @Column(name = "duration_ms")
    private long durationMs;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
