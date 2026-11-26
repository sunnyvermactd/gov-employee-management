package com.gov.ems.auth.entity;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "auth_audit_events", indexes = { @Index(name = "idx_auth_audit_email", columnList = "email"),
		@Index(name = "idx_auth_audit_created", columnList = "created_at") })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuthAuditEvent {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	@Column(name = "account_id")
	private Long accountId;
	@Column(length = 150)
	private String email;
	@Column(name = "event_type", nullable = false, length = 40)
	private String eventType;
	@Column(length = 100)
	private String ipAddress;
	@Column(length = 1000)
	private String userAgent;
	@Column(length = 30)
	private String status;
	@Column(length = 1000)
	private String reason;
	@Column(name = "correlation_id", length = 100)
	private String correlationId;
	@CreationTimestamp
	@Column(name = "created_at", updatable = false)
	private LocalDateTime createdAt;
}
