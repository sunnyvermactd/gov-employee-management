package com.gov.ems.service;

import com.gov.ems.common.enums.ApprovalStatus;
import com.gov.ems.common.enums.AuditAction;
import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.dto.auth.*;
import com.gov.ems.entity.*;
import com.gov.ems.exception.AccountLockedException;
import com.gov.ems.exception.BusinessValidationException;
import com.gov.ems.exception.ResourceNotFoundException;
import com.gov.ems.exception.UnauthorizedAccessException;
import com.gov.ems.repository.*;
import com.gov.ems.security.JwtUtils;
import com.gov.ems.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class AuthService {

    private final AppUserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final RoleRepository roleRepository;
    private final UserApprovalRepository userApprovalRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final AuditService auditService;

    @Value("${ems.security.max-failed-attempts:5}")
    private int maxFailedAttempts;

    @Transactional
    public SignupResponse signup(SignupRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new BusinessValidationException("Email address is already registered.");
        }
        if (userRepository.existsByMobileNo(request.getMobileNo())) {
            throw new BusinessValidationException("Mobile number is already registered.");
        }

        Department department = departmentRepository.findById(request.getDepartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with ID: " + request.getDepartmentId()));

        Role role = roleRepository.findByRoleCode(RoleCode.DEPARTMENT_ADMIN)
                .orElseThrow(() -> new ResourceNotFoundException("Role DEPARTMENT_ADMIN not found"));

        AppUser user = AppUser.builder()
                .fullName(request.getFullName())
                .email(request.getEmail())
                .mobileNo(request.getMobileNo())
                .password(passwordEncoder.encode(request.getPassword()))
                .department(department)
                .role(role)
                .enabled(false)
                .accountLocked(false)
                .failedLoginAttempts(0)
                .build();

        user = userRepository.save(user);

        UserApproval approval = UserApproval.builder()
                .user(user)
                .status(ApprovalStatus.PENDING)
                .remarks("Signup submitted. Awaiting Super Admin approval.")
                .build();

        userApprovalRepository.save(approval);

        auditService.logAction("AUTH", user.getId(), AuditAction.SIGNUP, user.getEmail(),
                null, approval.getStatus().name(), "Department Admin signup submitted for department: " + department.getDepartmentName());

        return SignupResponse.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .status(ApprovalStatus.PENDING)
                .message("Registration submitted successfully! Please wait for Department Administrator approval.")
                .build();
    }

    @Transactional
    public AuthResponse signin(SigninRequest request) {
        AppUser user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new UnauthorizedAccessException("Invalid email or password."));

        if (user.isAccountLocked()) {
            auditService.logAction("AUTH", user.getId(), AuditAction.LOGIN_FAILED, user.getEmail(),
                    null, null, "Login attempt on locked account");
            throw new AccountLockedException("Account is locked due to 5 consecutive failed login attempts. Please contact Administrator.");
        }

        Optional<UserApproval> approvalOpt = userApprovalRepository.findByUserId(user.getId());
        if (approvalOpt.isPresent()) {
            UserApproval approval = approvalOpt.get();
            if (approval.getStatus() == ApprovalStatus.PENDING) {
                throw new UnauthorizedAccessException("Your registration is pending approval by the Administrator.");
            } else if (approval.getStatus() == ApprovalStatus.REJECTED) {
                throw new UnauthorizedAccessException("Your registration request was rejected: " + approval.getRemarks());
            }
        }

        if (!user.isEnabled()) {
            throw new UnauthorizedAccessException("Your account is disabled. Please contact Administrator.");
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            int attempts = user.getFailedLoginAttempts() + 1;
            user.setFailedLoginAttempts(attempts);
            if (attempts >= maxFailedAttempts) {
                user.setAccountLocked(true);
                userRepository.save(user);
                auditService.logAction("AUTH", user.getId(), AuditAction.ACCOUNT_LOCK, user.getEmail(),
                        "ACTIVE", "LOCKED", "Account locked after " + attempts + " failed attempts");
                throw new AccountLockedException("Account locked due to 5 consecutive failed login attempts.");
            }
            userRepository.save(user);
            auditService.logAction("AUTH", user.getId(), AuditAction.LOGIN_FAILED, user.getEmail(),
                    null, null, "Failed login attempt (" + attempts + "/" + maxFailedAttempts + ")");
            throw new UnauthorizedAccessException("Invalid email or password.");
        }

        // Reset failed login attempts on success
        user.setFailedLoginAttempts(0);
        userRepository.save(user);

        UserPrincipal principal = new UserPrincipal(user);
        String accessToken = jwtUtils.generateAccessToken(principal);
        String refreshTokenStr = jwtUtils.generateRefreshToken(principal);

        // Delete existing refresh tokens for user and save new one
        refreshTokenRepository.deleteByUser(user);
        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .tokenHash(refreshTokenStr)
                .expiresAt(Instant.now().plusMillis(jwtUtils.getExpirationMs() * 7)) // 7 days
                .revoked(false)
                .build();
        refreshTokenRepository.save(refreshToken);

        auditService.logAction("AUTH", user.getId(), AuditAction.LOGIN_SUCCESS, user.getEmail(),
                null, null, "User signed in successfully");

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshTokenStr)
                .tokenType("Bearer")
                .expiresIn(jwtUtils.getExpirationMs() / 1000)
                .message("Sign in successful")
                .user(AuthResponse.UserSummary.builder()
                        .id(user.getId())
                        .fullName(user.getFullName())
                        .email(user.getEmail())
                        .role(user.getRole().getRoleCode().name())
                        .departmentId(user.getDepartment() != null ? user.getDepartment().getId() : null)
                        .departmentName(user.getDepartment() != null ? user.getDepartment().getDepartmentName() : "N/A")
                        .build())
                .build();
    }

    @Transactional
    public AuthResponse refreshToken(RefreshTokenRequest request) {
        RefreshToken token = refreshTokenRepository.findByTokenHash(request.getRefreshToken())
                .orElseThrow(() -> new UnauthorizedAccessException("Invalid refresh token."));

        if (token.isRevoked() || token.getExpiresAt().isBefore(Instant.now())) {
            throw new UnauthorizedAccessException("Refresh token is expired or revoked. Please sign in again.");
        }

        AppUser user = token.getUser();
        if (!user.isEnabled() || user.isAccountLocked()) {
            throw new UnauthorizedAccessException("Account disabled or locked.");
        }

        UserPrincipal principal = new UserPrincipal(user);
        String newAccessToken = jwtUtils.generateAccessToken(principal);

        auditService.logAction("AUTH", user.getId(), AuditAction.TOKEN_REFRESHED, user.getEmail(),
                null, null, "Access token refreshed");

        return AuthResponse.builder()
                .accessToken(newAccessToken)
                .refreshToken(request.getRefreshToken())
                .tokenType("Bearer")
                .expiresIn(jwtUtils.getExpirationMs() / 1000)
                .message("Token refreshed successfully")
                .user(AuthResponse.UserSummary.builder()
                        .id(user.getId())
                        .fullName(user.getFullName())
                        .email(user.getEmail())
                        .role(user.getRole().getRoleCode().name())
                        .departmentId(user.getDepartment() != null ? user.getDepartment().getId() : null)
                        .departmentName(user.getDepartment() != null ? user.getDepartment().getDepartmentName() : "N/A")
                        .build())
                .build();
    }

    @Transactional
    public void logout(String userEmail) {
        userRepository.findByEmail(userEmail).ifPresent(user -> {
            refreshTokenRepository.deleteByUser(user);
            auditService.logAction("AUTH", user.getId(), AuditAction.LOGOUT, userEmail,
                    null, null, "User logged out");
        });
    }

    @Transactional
    public void changePassword(String email, ChangePasswordRequest request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BusinessValidationException("New password and confirm password do not match.");
        }

        AppUser user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new BusinessValidationException("Current password is incorrect.");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        auditService.logAction("AUTH", user.getId(), AuditAction.PASSWORD_CHANGED, email,
                null, null, "Password changed successfully");
    }
}
