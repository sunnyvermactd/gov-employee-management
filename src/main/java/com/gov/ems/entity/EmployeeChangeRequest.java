package com.gov.ems.entity;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "employee_change_requests", indexes = {
		@Index(name = "idx_change_status_scope", columnList = "status,office_type,office_name"),
		@Index(name = "idx_change_employee", columnList = "employee_id") })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployeeChangeRequest {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "employee_id", nullable = false)
	private EmployeeProfile employee;
	@Column(nullable = false, length = 20)
	private String action;
	@Column(nullable = false, length = 20)
	private String status;
	@Column(name = "office_type", nullable = false, length = 100)
	private String officeType;
	@Column(name = "office_name", nullable = false, length = 200)
	private String officeName;
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "maker_id", nullable = false)
	private AppUser OFFICE_ADMIN_CREATER;
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "checker_id")
	private AppUser OFFICE_ADMIN_APPROVER;
	@Column(name = "payload_json", columnDefinition = "text")
	private String payloadJson;
	@Column(length = 500)
	private String remarks;
	@CreationTimestamp
	@Column(name = "created_at", updatable = false)
	private LocalDateTime createdAt;
	@Column(name = "decided_at")
	private LocalDateTime decidedAt;
}
