package com.gov.ems.service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gov.ems.auth.entity.AuthAccount;
import com.gov.ems.auth.repository.AuthAccountRepository;
import com.gov.ems.auth.repository.OtpChallengeRepository;
import com.gov.ems.common.enums.ApprovalStatus;
import com.gov.ems.common.enums.AuditAction;
import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.dto.auth.AuthResponse;
import com.gov.ems.dto.auth.ChangePasswordRequest;
import com.gov.ems.dto.auth.RefreshTokenRequest;
import com.gov.ems.dto.auth.SignupRequest;
import com.gov.ems.dto.auth.SignupResponse;
import com.gov.ems.entity.AppUser;
import com.gov.ems.entity.RefreshToken;
import com.gov.ems.entity.Role;
import com.gov.ems.entity.UserApproval;
import com.gov.ems.exception.AccountLockedException;
import com.gov.ems.exception.BusinessValidationException;
import com.gov.ems.exception.ResourceNotFoundException;
import com.gov.ems.exception.UnauthorizedAccessException;
import com.gov.ems.master.service.SignupMasterService;
import com.gov.ems.master.entity.OfficeMaster;
import com.gov.ems.master.repository.OfficeMasterRepository;
import com.gov.ems.master.repository.DepartmentDesignationRepository;
import com.gov.ems.repository.AppUserRepository;
import com.gov.ems.repository.RefreshTokenRepository;
import com.gov.ems.repository.RoleRepository;
import com.gov.ems.repository.UserApprovalRepository;
import com.gov.ems.security.JwtUtils;
import com.gov.ems.security.UserPrincipal;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class AuthService {
	private final AppUserRepository userRepository;
	private final RoleRepository roleRepository;
	private final UserApprovalRepository userApprovalRepository;
	private final RefreshTokenRepository refreshTokenRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtUtils jwtUtils;
	private final AuditService auditService;
	private final AuthAccountRepository authAccountRepository;
	private final OtpChallengeRepository otpChallengeRepository;
	private final OtpService otpService;
	private final AuthAuditService authAuditService;
	private final com.gov.ems.notification.NotificationClient notificationClient;
	private final SignupMasterService signupMasterService;
	private final OfficeMasterRepository officeMasterRepository;
	private final DepartmentDesignationRepository departmentDesignationRepository;

	@Value("${ems.security.max-failed-attempts:5}")
	private int maxFailedAttempts;

	@Transactional
	public SignupResponse signup(SignupRequest request, HttpServletRequest httpRequest) {
		String ip = clientIp(httpRequest);
		String ua = httpRequest.getHeader("User-Agent");
		RoleCode requestedRole = request.getRequestedRole() == null ? RoleCode.OFFICE_ADMIN_CREATER
				: request.getRequestedRole();

		String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
		String mobile = request.getMobileNo().trim();

		// Resolve identity against the main employee account first. A rejected or
		// deleted application is eligible to reapply even if the separate auth DB
		// is missing its row or still contains out-of-date contact details.
		// Never join an email from one main account to a mobile from another.
		AppUser byEmail = userRepository.findByEmailIgnoreCase(email).orElse(null);
		AppUser byMobile = userRepository.findByMobileNo(mobile).orElse(null);
		AuthAccount authByEmail = authAccountRepository.findByEmailIgnoreCase(email).orElse(null);
		AuthAccount authByMobile = authAccountRepository.findByMobileNo(mobile).orElse(null);
		boolean resubmitted = byEmail != null || byMobile != null;
		UserApproval previousApproval = null;
		AuthAccount previousAuthAccount = null;
		if (resubmitted) {
			if (byEmail == null || byMobile == null || !byEmail.getId().equals(byMobile.getId())) {
				String mobileHint = "";
				// Full registered number is displayed only for REJECTED or DELETED
				// applications when the submitted number is not linked to anyone.
				// NOTE: This public error reveals contact details for a known email;
				// administrators should secure this flow with verification and rate limits.
				if (byEmail != null && byMobile == null) {
					UserApproval matchedApproval = userApprovalRepository.findByUserId(byEmail.getId()).orElse(null);
					if (matchedApproval != null && (matchedApproval.getStatus() == ApprovalStatus.REJECTED
							|| matchedApproval.getStatus() == ApprovalStatus.DELETED)
							&& byEmail.getMobileNo() != null && !byEmail.getMobileNo().isBlank()) {
						mobileHint = " Registered mobile number: " + byEmail.getMobileNo().trim() + ".";
					}
				}
				throw new BusinessValidationException(
						"This email and mobile number do not match the same registered account."
						+ mobileHint + " For reapplication, enter the original registered email and mobile number. "
						+ "Contact the Administrator if either has changed.");
			}
			previousApproval = userApprovalRepository.findByUserId(byEmail.getId()).orElse(null);
			if (previousApproval != null) {
				switch (previousApproval.getStatus()) {
					case PENDING -> throw new BusinessValidationException(
							"Your registration request is pending for approval by the Admin. You cannot submit another application at this time.");
					case APPROVED -> throw new BusinessValidationException(
							"Your registration is already approved. Please sign in instead of applying again.");
					case REJECTED, DELETED -> { /* Eligible for reapplication. */ }
				}
			} else if (byEmail.isEnabled()) {
				throw new BusinessValidationException("An active account already exists with this email and mobile number.");
			}
			// Use the immutable employeeUserId link, not four independent exact
			// contact lookups. This handles old auth records that are missing or
			// have drifted from app_users without creating duplicate identities.
			previousAuthAccount = authAccountRepository.findByEmployeeUserId(byEmail.getId()).orElse(null);
			if ((authByEmail != null && (previousAuthAccount == null
					|| !authByEmail.getId().equals(previousAuthAccount.getId())))
					|| (authByMobile != null && (previousAuthAccount == null
						|| !authByMobile.getId().equals(previousAuthAccount.getId())))) {
				throw new BusinessValidationException(
						"This email or mobile number is assigned to a different authentication account. "
						+ "Contact the Administrator to correct the account mapping before reapplying.");
			}
		} else if (authByEmail != null || authByMobile != null) {
			// An auth-only account must never be overwritten or re-linked merely
			// because someone has entered its email or mobile number.
			throw new BusinessValidationException(
					"This email or mobile number is already registered in the authentication system. "
					+ "Contact the Administrator to repair the account before applying again.");
		}

		if (requestedRole != RoleCode.OFFICE_ADMIN_CREATER && requestedRole != RoleCode.OFFICE_ADMIN_APPROVER && requestedRole != RoleCode.DEPARTMENT_ADMIN) {
			throw new UnauthorizedAccessException("Public signup is available only for OFFICE_ADMIN_CREATER, OFFICE_ADMIN_APPROVER or Department Admin accounts. Super Admin is reserved for admin@ems.gov.in.");
		}

		if (!java.util.Objects.equals(request.getPassword(), request.getConfirmPassword()))
			throw new BusinessValidationException("Password and Confirm Password must match.");
		String canonicalOfficeType = null;
		String canonicalOfficeName = null;
		String canonicalDepartmentDesignation = null;
		if (requestedRole == RoleCode.DEPARTMENT_ADMIN) {
			if (request.getDepartmentDesignation() == null || request.getDepartmentDesignation().isBlank())
				throw new BusinessValidationException("Department Designation is required for Department Admin.");

			var selectedDesignation = departmentDesignationRepository.findByNameAndActiveTrue(request.getDepartmentDesignation().trim())
				.orElseThrow(() -> new BusinessValidationException("Please select a valid Department Designation."));
			canonicalDepartmentDesignation = selectedDesignation.getName();

			// Only Deputy Commissioner and Assistant Commissioner are office-bound
			// Department Admin accounts. All other department designations must not
			// carry an office scope at signup.
			boolean officeBound = java.util.Set.of(
					"DEPUTY_COMMISSIONER_OF_TAXES",
					"ASSISTANT_COMMISSIONER_OF_TAXES")
					.contains(selectedDesignation.getCode());

			if (officeBound) {
				if (request.getOfficeType() == null || request.getOfficeType().isBlank()
						|| request.getOfficeName() == null || request.getOfficeName().isBlank()) {
					throw new BusinessValidationException(
							"Office Type and Office are required for Deputy Commissioner of Taxes and Assistant Commissioner of Taxes.");
				}
				OfficeMaster selectedOffice = officeMasterRepository
						.findByOfficeType_CodeAndOfficeNameAndActiveTrue(request.getOfficeType().trim(), request.getOfficeName().trim())
						.orElseThrow(() -> new BusinessValidationException("Please select a valid office."));
				canonicalOfficeType = selectedOffice.getOfficeType().getCode().trim();
				canonicalOfficeName = selectedOffice.getOfficeName().trim();
			} else {
				if ((request.getOfficeType() != null && !request.getOfficeType().isBlank())
						|| (request.getOfficeName() != null && !request.getOfficeName().isBlank())) {
					throw new BusinessValidationException(
							"Office Type and Office must not be selected for this Department Designation.");
				}
			}
		} else {
			if (request.getOfficeType() == null || request.getOfficeType().isBlank()
					|| request.getOfficeName() == null || request.getOfficeName().isBlank()) {
				throw new BusinessValidationException("Office Type and Office are required for OFFICE_ADMIN_CREATER/OFFICE_ADMIN_APPROVER signup.");
			}
			OfficeMaster selectedOffice = officeMasterRepository
					.findByOfficeType_CodeAndOfficeNameAndActiveTrue(request.getOfficeType().trim(), request.getOfficeName().trim())
					.orElseThrow(() -> new BusinessValidationException("Please select a valid office."));
			canonicalOfficeType = selectedOffice.getOfficeType().getCode().trim();
			canonicalOfficeName = selectedOffice.getOfficeName().trim();
		}
		signupMasterService.validateSignupMasters(canonicalOfficeType, canonicalOfficeName,
				requestedRole.name(), request.getOtpChannel(), canonicalDepartmentDesignation);

		RoleCode actualRole = requestedRole;

		Role role = roleRepository.findByRoleCode(actualRole)
				.orElseThrow(() -> new ResourceNotFoundException("Role " + actualRole + " not found"));


		AppUser user;
		AuthAccount authAccount;
		UserApproval approval;
		String passwordHash = passwordEncoder.encode(request.getPassword());
		if (resubmitted) {
			user = byEmail;
			authAccount = previousAuthAccount;
			approval = previousApproval;

			// Reuse the employee identity. If the authentication row was lost,
			// recreate it with the same employee ID; never create a second AppUser.
			refreshTokenRepository.deleteByUser(user);
			if (authAccount == null) {
				authAccount = AuthAccount.builder()
						.employeeUserId(user.getId()).build();
			} else {
				otpChallengeRepository.deleteAllByAccountIdForReapplication(authAccount.getId());
			}
			user.setFullName(request.getFullName().trim());
			user.setPassword(passwordHash);
			user.setRole(role);
			user.setOfficeType(canonicalOfficeType);
			user.setOfficeName(canonicalOfficeName);
			user.setDesignation(canonicalDepartmentDesignation);
			user.setEnabled(false);
			user.setAccountLocked(false);
			user.setFailedLoginAttempts(0);
			userRepository.save(user);

			authAccount.setFullName(user.getFullName());
			// Repair legacy contact drift between ems_db and ems_auth_db after
			// confirming no other auth account owns either contact value.
			authAccount.setEmail(user.getEmail());
			authAccount.setMobileNo(user.getMobileNo());
			authAccount.setPasswordHash(passwordHash);
			authAccount.setRoleCode(actualRole);
			authAccount.setOfficeType(canonicalOfficeType);
			authAccount.setOfficeName(canonicalOfficeName);
			authAccount.setDesignation(canonicalDepartmentDesignation);
			authAccount.setEnabled(false);
			authAccount.setSignupOtpVerified(false);
			authAccount.setAccountLocked(false);
			authAccount.setFailedLoginAttempts(0);
			authAccountRepository.save(authAccount);

			if (approval == null) { // Legacy hard-deleted requests.
				approval = UserApproval.builder().user(user).build();
			}
			approval.setStatus(ApprovalStatus.PENDING);
			approval.setRemarks("Registration resubmitted. Signup OTP and administrator approval required.");
			approval.setOtpBypassed(false);
			approval.setSubmittedAt(LocalDateTime.now());
			approval.setApprovedBy(null);
			approval.setApprovedAt(null);
			userApprovalRepository.save(approval);
			auditService.logAction("ADMIN", user.getId(), AuditAction.SIGNUP_RESUBMITTED,
					user.getEmail(), "REJECTED/DELETED", "PENDING", "New registration request submitted");
		} else {
			user = AppUser.builder().fullName(request.getFullName().trim())
					.email(email).mobileNo(mobile)
					.password(passwordHash).role(role).officeType(canonicalOfficeType)
					.officeName(canonicalOfficeName).designation(canonicalDepartmentDesignation)
					.enabled(false).accountLocked(false).failedLoginAttempts(0).build();
			user = userRepository.save(user);

			authAccount = AuthAccount.builder().employeeUserId(user.getId()).fullName(user.getFullName())
					.email(user.getEmail()).mobileNo(user.getMobileNo())
					.passwordHash(passwordHash).roleCode(actualRole)
					.officeType(canonicalOfficeType).officeName(canonicalOfficeName)
					.designation(canonicalDepartmentDesignation).enabled(false)
					.accountLocked(false).failedLoginAttempts(0).build();
			authAccount = authAccountRepository.save(authAccount);

			approval = UserApproval.builder().user(user).status(ApprovalStatus.PENDING)
					.submittedAt(LocalDateTime.now())
					.remarks("Signup submitted. OTP verification and System Administrator approval are required.").build();
			userApprovalRepository.save(approval);
		}

		authAuditService.log(authAccount.getId(), user.getEmail(), resubmitted ? "SIGNUP_RESUBMITTED" : "SIGNUP_REQUEST",
				ip, ua, "PENDING", null, correlationId(httpRequest));
		otpService.send(authAccount, "SIGNUP", ip, "EMAIL".equalsIgnoreCase(request.getOtpChannel()) ? "EMAIL" : "SMS");

		return SignupResponse.builder().id(user.getId()).fullName(user.getFullName()).email(user.getEmail())
				.status(ApprovalStatus.PENDING)
				.message("Signup submitted. Verify the signup OTP sent via your selected channel, then wait for Admin approval.")
				.build();
	}

	@Transactional(readOnly=true)
	public AuthAccount findAuthAccountForSignup(String email) {
		return authAccountRepository.findByEmailIgnoreCase(email)
				.orElseThrow(() -> new UnauthorizedAccessException("Signup request not found."));
	}

	@Transactional
	public void resendSignupOtp(AuthAccount account, String channel, HttpServletRequest request) {
		ensurePendingSignup(account);
		otpService.send(account, "SIGNUP", clientIp(request), "EMAIL".equalsIgnoreCase(channel) ? "EMAIL" : "SMS");
		authAuditService.log(account.getId(), account.getEmail(), "OTP_RESENT", clientIp(request), request.getHeader("User-Agent"), "SUCCESS", "Signup OTP resent", correlationId(request));
	}

	public void verifySignupOtp(String email, String otp, HttpServletRequest request) {
		AuthAccount account = authAccountRepository.findByEmailIgnoreCase(email)
				.orElseThrow(() -> new UnauthorizedAccessException("Signup request not found."));
		ensurePendingSignup(account);
		otpService.verify(account, "SIGNUP", otp);
		account.setSignupOtpVerified(true);
		authAccountRepository.save(account);
		authAuditService.log(account.getId(), account.getEmail(), "OTP_VERIFIED", clientIp(request),
				request.getHeader("User-Agent"), "SUCCESS", "Signup OTP verified", correlationId(request));
	}

	private void ensurePendingSignup(AuthAccount account) {
		UserApproval approval = userApprovalRepository.findByUserId(account.getEmployeeUserId())
				.orElseThrow(() -> new UnauthorizedAccessException("No pending signup request exists."));
		if (approval.getStatus() != ApprovalStatus.PENDING)
			throw new UnauthorizedAccessException("This signup is no longer pending OTP verification.");
	}

	/**
	 * Username/password sign in used by the web login page. Username is the
	 * registered email address or mobile number. OTP login remains available
	 * through the REST endpoints for backward compatibility.
	 */
	@Transactional
	public AuthResponse signin(String username, String rawPassword, HttpServletRequest request) {
		AuthAccount authAccount = findAuthAccount(username);
		AppUser user = userRepository.findById(authAccount.getEmployeeUserId())
				.orElseThrow(() -> new UnauthorizedAccessException("User account is not available."));

		if (authAccount.isAccountLocked() || user.isAccountLocked()) {
			throw new AccountLockedException("Account is locked. Please contact Administrator.");
		}

		Optional<UserApproval> approvalOpt = userApprovalRepository.findByUserId(user.getId());
		if (approvalOpt.isPresent()) {
			UserApproval approval = approvalOpt.get();
			if (approval.getStatus() == ApprovalStatus.PENDING) {
				throw new UnauthorizedAccessException("Your registration is pending approval by the Administrator.");
			}
			if (approval.getStatus() == ApprovalStatus.REJECTED || approval.getStatus() == ApprovalStatus.DELETED) {
				throw new UnauthorizedAccessException("Your registration request was "
						+ approval.getStatus().name().toLowerCase(Locale.ROOT) + ". You may submit a new registration request.");
			}
		}

		if (!user.isEnabled() || !authAccount.isEnabled()) {
			throw new UnauthorizedAccessException("Your account is disabled. Please contact Administrator.");
		}

		String passwordHash = authAccount.getPasswordHash();
		if (passwordHash == null || passwordHash.isBlank()) {
			passwordHash = user.getPassword();
		}
		if (passwordHash == null || !passwordEncoder.matches(rawPassword, passwordHash)) {
			registerFailedLogin(authAccount, user, request);
			throw new UnauthorizedAccessException("Invalid username or password.");
		}

		if (user.getFailedLoginAttempts() != 0) {
			user.setFailedLoginAttempts(0);
			userRepository.save(user);
		}
		if (authAccount.getFailedLoginAttempts() != 0) {
			authAccount.setFailedLoginAttempts(0);
			authAccountRepository.save(authAccount);
		}

		UserPrincipal principal = new UserPrincipal(user);
		String accessToken = jwtUtils.generateAccessToken(principal);
		String refreshTokenStr = jwtUtils.generateRefreshToken(principal);
		refreshTokenRepository.deleteByUser(user);
		refreshTokenRepository.save(RefreshToken.builder().user(user).tokenHash(refreshTokenStr)
				.expiresAt(Instant.now().plusMillis(jwtUtils.getExpirationMs() * 7)).revoked(false).build());

		authAuditService.log(authAccount.getId(), authAccount.getEmail(), "LOGIN_SUCCESS", clientIp(request),
				request.getHeader("User-Agent"), "SUCCESS", "Username/password login successful",
				correlationId(request));
		auditService.logAction("AUTH", user.getId(), AuditAction.LOGIN_SUCCESS, user.getEmail(), null, null,
				"Username/password sign in successful");
		// Never block login on the notification server. The notification is an
		// auxiliary operation and may be on another host/network.
		CompletableFuture.runAsync(() -> notificationClient.sendLoginNotification(
				user.getEmail(), user.getMobileNo(), user.getFullName(), clientIp(request)));

		return AuthResponse.builder().accessToken(accessToken).refreshToken(refreshTokenStr).tokenType("Bearer")
				.expiresIn(jwtUtils.getExpirationMs() / 1000).message("Sign in successful")
				.user(AuthResponse.UserSummary.builder().id(user.getId()).fullName(user.getFullName())
						.email(user.getEmail()).role(user.getRole().getRoleCode().name())
						.officeType(user.getOfficeType()).officeName(user.getOfficeName()).build())
				.build();
	}

	private void registerFailedLogin(AuthAccount authAccount, AppUser user, HttpServletRequest request) {
		int authAttempts = authAccount.getFailedLoginAttempts() + 1;
		int userAttempts = user.getFailedLoginAttempts() + 1;
		authAccount.setFailedLoginAttempts(authAttempts);
		user.setFailedLoginAttempts(userAttempts);
		if (authAttempts >= maxFailedAttempts || userAttempts >= maxFailedAttempts) {
			authAccount.setAccountLocked(true);
			user.setAccountLocked(true);
		}
		authAccountRepository.save(authAccount);
		userRepository.save(user);
		authAuditService.log(authAccount.getId(), authAccount.getEmail(), "LOGIN_FAILED", clientIp(request),
				request.getHeader("User-Agent"), "INVALID_CREDENTIALS", "Invalid username/password",
				correlationId(request));
	}

	public void requestLoginOtp(String identifier, String channel, HttpServletRequest request) {
		AuthAccount account = findAuthAccount(identifier);
		String ip = clientIp(request);
		authAuditService.log(account.getId(), account.getEmail(), "LOGIN_REQUEST", ip, request.getHeader("User-Agent"),
				"OTP_PENDING", null, correlationId(request));
		String normalizedChannel = "EMAIL".equalsIgnoreCase(channel) ? "EMAIL" : "SMS";
		otpService.send(account, "LOGIN", ip, normalizedChannel);
	}

	@Transactional
	public AuthResponse verifyLoginOtp(String identifier, String otp, HttpServletRequest request) {
		AuthAccount authAccount = findAuthAccount(identifier);
		AppUser user = userRepository.findById(authAccount.getEmployeeUserId())
				.orElseThrow(() -> new UnauthorizedAccessException("User account is not available."));

		if (authAccount.isAccountLocked() || user.isAccountLocked()) {
			authAuditService.log(authAccount.getId(), authAccount.getEmail(), "LOGIN_FAILED", clientIp(request),
					request.getHeader("User-Agent"), "LOCKED", "Locked account", correlationId(request));
			throw new AccountLockedException("Account is locked. Please contact Administrator.");
		}

		Optional<UserApproval> approvalOpt = userApprovalRepository.findByUserId(user.getId());
		if (approvalOpt.isPresent()) {
			UserApproval approval = approvalOpt.get();
			if (approval.getStatus() == ApprovalStatus.PENDING)
				throw new UnauthorizedAccessException("Your registration is pending approval by the Administrator.");
			if (approval.getStatus() == ApprovalStatus.REJECTED || approval.getStatus() == ApprovalStatus.DELETED)
				throw new UnauthorizedAccessException("Your registration request was "
						+ approval.getStatus().name().toLowerCase(Locale.ROOT) + ". You may submit a new registration request.");
		}
		if (!user.isEnabled() || !authAccount.isEnabled())
			throw new UnauthorizedAccessException("Your account is disabled. Please contact Administrator.");
		if (!authAccount.isSignupOtpVerified()
				&& approvalOpt.map(UserApproval::isOtpBypassed).orElse(false) == false)
			throw new UnauthorizedAccessException("Signup OTP verification is required before login.");

		otpService.verify(authAccount, "LOGIN", otp);
		if (user.getFailedLoginAttempts() != 0) {
			user.setFailedLoginAttempts(0);
			userRepository.save(user);
		}
		if (authAccount.getFailedLoginAttempts() != 0) {
			authAccount.setFailedLoginAttempts(0);
			authAccountRepository.save(authAccount);
		}

		UserPrincipal principal = new UserPrincipal(user);
		String accessToken = jwtUtils.generateAccessToken(principal);
		String refreshTokenStr = jwtUtils.generateRefreshToken(principal);
		refreshTokenRepository.deleteByUser(user);
		refreshTokenRepository.save(RefreshToken.builder().user(user).tokenHash(refreshTokenStr)
				.expiresAt(Instant.now().plusMillis(jwtUtils.getExpirationMs() * 7)).revoked(false).build());

		authAuditService.log(authAccount.getId(), authAccount.getEmail(), "LOGIN_SUCCESS", clientIp(request),
				request.getHeader("User-Agent"), "SUCCESS", "OTP login successful", correlationId(request));
		auditService.logAction("AUTH", user.getId(), AuditAction.LOGIN_SUCCESS, user.getEmail(), null, null,
				"OTP sign in successful");
		notificationClient.sendLoginNotification(user.getEmail(), user.getMobileNo(), user.getFullName(),
				clientIp(request));

		return AuthResponse.builder().accessToken(accessToken).refreshToken(refreshTokenStr).tokenType("Bearer")
				.expiresIn(jwtUtils.getExpirationMs() / 1000).message("Sign in successful")
				.user(AuthResponse.UserSummary.builder().id(user.getId()).fullName(user.getFullName())
						.email(user.getEmail()).role(user.getRole().getRoleCode().name())
						.officeType(user.getOfficeType()).officeName(user.getOfficeName()).build())
				.build();
	}

	private AuthAccount findAuthAccount(String identifier) {
		String value = identifier == null ? "" : identifier.trim();
		AuthAccount account = value.contains("@") ? authAccountRepository.findByEmailIgnoreCase(value).orElse(null)
				: authAccountRepository.findByMobileNo(value).orElse(null);
		if (account == null) {
			// Bootstrap legacy accounts into the authentication database on first OTP
			// request.
			AppUser legacy = value.contains("@") ? userRepository.findByEmail(value).orElse(null)
					: userRepository.findByMobileNo(value).orElse(null);
			if (legacy == null)
				throw new UnauthorizedAccessException("Invalid email/mobile number.");
			account = authAccountRepository.findByEmployeeUserId(legacy.getId())
					.orElseGet(() -> authAccountRepository.save(AuthAccount.builder().employeeUserId(legacy.getId())
							.fullName(legacy.getFullName()).email(legacy.getEmail()).mobileNo(legacy.getMobileNo())
							.passwordHash(legacy.getPassword()).roleCode(legacy.getRole().getRoleCode())
							.enabled(legacy.isEnabled()).signupOtpVerified(true).accountLocked(legacy.isAccountLocked())
							.failedLoginAttempts(legacy.getFailedLoginAttempts()).build()));
		}
		return account;
	}

	@Transactional
	public AuthResponse refreshToken(RefreshTokenRequest request) {
		RefreshToken token = refreshTokenRepository.findByTokenHash(request.getRefreshToken())
				.orElseThrow(() -> new UnauthorizedAccessException("Invalid refresh token."));
		if (token.isRevoked() || token.getExpiresAt().isBefore(Instant.now()))
			throw new UnauthorizedAccessException("Refresh token is expired or revoked. Please sign in again.");
		AppUser user = token.getUser();
		if (!user.isEnabled() || user.isAccountLocked())
			throw new UnauthorizedAccessException("Account disabled or locked.");
		UserPrincipal principal = new UserPrincipal(user);
		String newAccessToken = jwtUtils.generateAccessToken(principal);
		auditService.logAction("AUTH", user.getId(), AuditAction.TOKEN_REFRESHED, user.getEmail(), null, null,
				"Access token refreshed");
		return AuthResponse.builder().accessToken(newAccessToken).refreshToken(request.getRefreshToken())
				.tokenType("Bearer").expiresIn(jwtUtils.getExpirationMs() / 1000)
				.message("Token refreshed successfully")
				.user(AuthResponse.UserSummary.builder().id(user.getId()).fullName(user.getFullName())
						.email(user.getEmail()).role(user.getRole().getRoleCode().name())
						.officeType(user.getOfficeType()).officeName(user.getOfficeName()).build())
				.build();
	}

	@Transactional
	public void logout(String userEmail) {
		userRepository.findByEmail(userEmail).ifPresent(user -> {
			refreshTokenRepository.deleteByUser(user);
			authAccountRepository.findByEmployeeUserId(user.getId()).ifPresent(a -> authAuditService.log(a.getId(),
					a.getEmail(), "LOGOUT", null, null, "SUCCESS", "User logged out", null));
			auditService.logAction("AUTH", user.getId(), AuditAction.LOGOUT, userEmail, null, null, "User logged out");
		});
	}

	@Transactional
	public void changePassword(String email, ChangePasswordRequest request) {
		if (!request.getNewPassword().equals(request.getConfirmPassword()))
			throw new BusinessValidationException("New password and confirm password do not match.");
		AppUser user = userRepository.findByEmail(email)
				.orElseThrow(() -> new ResourceNotFoundException("User not found"));
		AuthAccount account = authAccountRepository.findByEmployeeUserId(user.getId()).orElse(null);
		String currentHash = account != null && account.getPasswordHash() != null
				? account.getPasswordHash() : user.getPassword();
		if (currentHash == null || !passwordEncoder.matches(request.getOldPassword(), currentHash))
			throw new UnauthorizedAccessException("Current password is incorrect.");
		if (passwordEncoder.matches(request.getNewPassword(), currentHash))
			throw new BusinessValidationException("New password must be different from the current password.");
		String hash = passwordEncoder.encode(request.getNewPassword());
		user.setPassword(hash);
		userRepository.save(user);
		if (account != null) {
			account.setPasswordHash(hash);
			authAccountRepository.save(account);
		}
		refreshTokenRepository.deleteByUser(user);
		auditService.logAction("AUTH", user.getId(), AuditAction.PASSWORD_CHANGED, email, null, null,
				"Password changed successfully");
	}

	private String clientIp(HttpServletRequest request) {
		String forwarded = request.getHeader("X-Forwarded-For");
		if (forwarded != null && !forwarded.isBlank())
			return forwarded.split(",")[0].trim();
		String real = request.getHeader("X-Real-IP");
		return real != null && !real.isBlank() ? real : request.getRemoteAddr();
	}

	private String correlationId(HttpServletRequest request) {
		return request.getHeader("X-Correlation-ID");
	}
}
