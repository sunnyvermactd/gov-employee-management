package com.gov.ems.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gov.ems.auth.repository.AuthAccountRepository;
import com.gov.ems.repository.RefreshTokenRepository;
import com.gov.ems.common.enums.ApprovalStatus;
import com.gov.ems.common.enums.AuditAction;
import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.dto.admin.ApprovalDecisionRequest;
import com.gov.ems.dto.admin.UserApprovalDto;
import com.gov.ems.entity.AppUser;
import com.gov.ems.entity.UserApproval;
import com.gov.ems.exception.BusinessValidationException;
import com.gov.ems.exception.ResourceNotFoundException;
import com.gov.ems.repository.AppUserRepository;
import com.gov.ems.master.repository.AccountTypeMasterRepository;
import com.gov.ems.repository.UserApprovalRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class AdminService {
    private final UserApprovalRepository userApprovalRepository;
    private final AppUserRepository userRepository;
    private final AuditService auditService;
    private final AuthAccountRepository authAccountRepository;
    private final AccountTypeMasterRepository accountTypeMasterRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    @Transactional(readOnly = true)
    public List<UserApprovalDto> getAllApprovals() {
        return userApprovalRepository.findByStatusNotOrderBySubmittedAtDesc(ApprovalStatus.DELETED).stream().map(this::mapToApprovalDto).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<UserApprovalDto> getPendingApprovals() {
        return userApprovalRepository.findByStatus(ApprovalStatus.PENDING).stream().map(this::mapToApprovalDto).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public UserApprovalDto getApprovalById(Long id) {
        return mapToApprovalDto(userApprovalRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Approval request not found with ID: " + id)));
    }

    @Transactional
    public UserApprovalDto decideUserApproval(Long approvalId, ApprovalDecisionRequest request, String adminEmail) {
        return decideUserApproval(approvalId, request, adminEmail, false);
    }

    // Deliberate Super Admin override: separate from the normal OTP-required approval.
    @Transactional
    public UserApprovalDto approveWithoutOtp(Long approvalId, String adminEmail) {
        return decideUserApproval(approvalId,
                new ApprovalDecisionRequest(ApprovalStatus.APPROVED, "Approved by Super Admin without signup OTP"),
                adminEmail, true);
    }

    private UserApprovalDto decideUserApproval(Long approvalId, ApprovalDecisionRequest request,
                                                String adminEmail, boolean bypassSignupOtp) {
        UserApproval approval = userApprovalRepository.findById(approvalId)
                .orElseThrow(() -> new ResourceNotFoundException("Approval request not found with ID: " + approvalId));
        if (approval.getStatus() != ApprovalStatus.PENDING)
            throw new BusinessValidationException("Only pending registration requests can be approved or rejected.");
        AppUser superAdmin = userRepository.findByEmail(adminEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Super Admin user not found"));
        AppUser target = approval.getUser();
        if (request.getStatus() == ApprovalStatus.APPROVED) {
            var authAccount = authAccountRepository.findByEmployeeUserId(target.getId())
                    .orElseThrow(() -> new BusinessValidationException("Authentication account is missing."));
            if (!bypassSignupOtp && !authAccount.isSignupOtpVerified()) {
                throw new BusinessValidationException("Signup OTP has not been verified. Use 'Approve without OTP' only if an override is intended.");
            }
            if ((target.getRole().getRoleCode() == RoleCode.OFFICE_ADMIN_CREATER
                    || target.getRole().getRoleCode() == RoleCode.OFFICE_ADMIN_APPROVER)
                    && userRepository.existsByOfficeTypeIgnoreCaseAndOfficeNameIgnoreCaseAndRoleRoleCodeAndEnabledTrueAndIdNot(
                    target.getOfficeType(), target.getOfficeName(), target.getRole().getRoleCode(), target.getId())) {
                throw new BusinessValidationException("This office already has an active " + target.getRole().getRoleCode()
                        + ". Only one " + target.getRole().getRoleCode() + " is permitted per office.");
            }
            target.setEnabled(true);
            target.setAccountLocked(false);
            approval.setStatus(ApprovalStatus.APPROVED);
            approval.setOtpBypassed(bypassSignupOtp && !authAccount.isSignupOtpVerified());
            approval.setRemarks(request.getRemarks() != null ? request.getRemarks() : "Approved by Super Admin");
            approval.setApprovedBy(superAdmin);
            approval.setApprovedAt(LocalDateTime.now());
            auditService.logAction("ADMIN", target.getId(),
                    bypassSignupOtp ? AuditAction.SIGNUP_APPROVED_WITHOUT_OTP : AuditAction.SIGNUP_APPROVED,
                    adminEmail, "PENDING", "APPROVED",
                    (bypassSignupOtp ? "Signup OTP bypassed by Super Admin for: " : "Approved signup for user: ") + target.getEmail());
        } else if (request.getStatus() == ApprovalStatus.REJECTED) {
            target.setEnabled(false);
            approval.setStatus(ApprovalStatus.REJECTED);
            approval.setOtpBypassed(false);
            approval.setRemarks(request.getRemarks() != null ? request.getRemarks() : "Rejected by Super Admin. You may reapply using the same email and mobile number.");
            approval.setApprovedBy(superAdmin);
            approval.setApprovedAt(LocalDateTime.now());
            refreshTokenRepository.deleteByUser(target);
            auditService.logAction("ADMIN", target.getId(), AuditAction.SIGNUP_REJECTED, adminEmail,
                    "PENDING", "REJECTED", "Rejected signup for user: " + target.getEmail());
        } else {
            throw new BusinessValidationException("Only approval or rejection is allowed.");
        }
        userRepository.save(target);
        syncAuthAccount(target);
        userApprovalRepository.save(approval);
        return mapToApprovalDto(approval);
    }

    @Transactional
    public void deleteApproval(Long approvalId, String adminEmail) {
        UserApproval approval = userApprovalRepository.findById(approvalId)
                .orElseThrow(() -> new ResourceNotFoundException("Approval request not found with ID: " + approvalId));
        userRepository.findByEmail(adminEmail).orElseThrow(() -> new ResourceNotFoundException("Super Admin user not found"));
        if (approval.getStatus() == ApprovalStatus.DELETED)
            throw new BusinessValidationException("Approval request is already deleted.");
        AppUser target = approval.getUser();
        ApprovalStatus previous = approval.getStatus();
        target.setEnabled(false);
        refreshTokenRepository.deleteByUser(target);
        userRepository.save(target);
        syncAuthAccount(target);
        // Soft delete keeps the original identity and audit trail intact while
        // removing the request from the admin list. Applicant can now reapply.
        approval.setStatus(ApprovalStatus.DELETED);
        approval.setOtpBypassed(false);
        approval.setRemarks("Deleted by Super Admin. Applicant may submit a new registration request.");
        userApprovalRepository.save(approval);
        auditService.logAction("ADMIN", target.getId(), AuditAction.SIGNUP_DELETED,
                adminEmail, previous.name(), "DELETED", "Deleted approval request for: " + target.getEmail());
    }

    private void syncAuthAccount(AppUser target) {
        authAccountRepository.findByEmployeeUserId(target.getId()).ifPresent(a -> {
            a.setEnabled(target.isEnabled());
            a.setAccountLocked(target.isAccountLocked());
            authAccountRepository.save(a);
        });
    }

    private UserApprovalDto mapToApprovalDto(UserApproval approval) {
        AppUser u = approval.getUser();
        String roleCode = u.getRole() != null && u.getRole().getRoleCode() != null
                ? u.getRole().getRoleCode().name()
                : null;
        String accountType = roleCode == null ? null
                : accountTypeMasterRepository.findByRoleCodeAndActiveTrue(roleCode)
                    .map(master -> master.getName())
                    .orElse(roleCode.replace('_', ' '));

        return UserApprovalDto.builder()
                .id(approval.getId())
                .userId(u.getId())
                .userFullName(u.getFullName())
                .userEmail(u.getEmail())
                .userMobileNo(u.getMobileNo())
                .officeType(u.getOfficeType())
                .officeName(u.getOfficeName())
                .accountType(accountType)
                .roleCode(roleCode)
                .status(approval.getStatus())
                .otpBypassed(approval.isOtpBypassed())
                .remarks(approval.getRemarks())
                .approvedByName(approval.getApprovedBy() != null ? approval.getApprovedBy().getFullName() : null)
                .approvedAt(approval.getApprovedAt())
                .createdAt(approval.getSubmittedAt() != null ? approval.getSubmittedAt() : approval.getCreatedAt())
                .build();
    }
}
