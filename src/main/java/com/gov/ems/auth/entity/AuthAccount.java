package com.gov.ems.auth.entity;

import com.gov.ems.common.enums.RoleCode;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "auth_accounts", indexes = { @Index(name = "idx_auth_account_email", columnList = "email"),
		@Index(name = "idx_auth_account_mobile", columnList = "mobile_no") })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuthAccount {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "employee_user_id", nullable = false, unique = true)
	private Long employeeUserId;

	@Column(name = "full_name", nullable = false, length = 100)
	private String fullName;

	@Column(nullable = false, unique = true, length = 150)
	private String email;

	@Column(name = "mobile_no", nullable = false, unique = true, length = 15)
	private String mobileNo;

	@Column(name = "password_hash", length = 255)
	private String passwordHash;

	@Enumerated(EnumType.STRING)
	@Column(name = "role_code", nullable = false, length = 50)
	private RoleCode roleCode;

	@Column(length = 150)
	private String designation;

	@Column(name = "office_type", length = 30)
	private String officeType;

	@Column(name = "office_name", length = 200)
	private String officeName;

	@Column(nullable = false)
	@Builder.Default
	private boolean enabled = false;

	@Column(name = "signup_otp_verified", nullable = false)
	@Builder.Default
	private boolean signupOtpVerified = false;

	@Column(name = "account_locked", nullable = false)
	@Builder.Default
	private boolean accountLocked = false;

	@Column(name = "failed_login_attempts", nullable = false)
	@Builder.Default
	private int failedLoginAttempts = 0;

	@CreationTimestamp
	@Column(name = "created_at", updatable = false)
	private LocalDateTime createdAt;

	@UpdateTimestamp
	@Column(name = "updated_at")
	private LocalDateTime updatedAt;
}
