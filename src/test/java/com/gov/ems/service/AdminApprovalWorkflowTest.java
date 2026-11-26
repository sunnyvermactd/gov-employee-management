package com.gov.ems.service;

import com.gov.ems.auth.entity.AuthAccount;
import com.gov.ems.auth.repository.AuthAccountRepository;
import com.gov.ems.common.enums.ApprovalStatus;
import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.dto.admin.ApprovalDecisionRequest;
import com.gov.ems.entity.AppUser;
import com.gov.ems.entity.Role;
import com.gov.ems.entity.UserApproval;
import com.gov.ems.exception.BusinessValidationException;
import com.gov.ems.master.repository.AccountTypeMasterRepository;
import com.gov.ems.repository.AppUserRepository;
import com.gov.ems.repository.RefreshTokenRepository;
import com.gov.ems.repository.UserApprovalRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminApprovalWorkflowTest {
    @Mock UserApprovalRepository approvals;
    @Mock AppUserRepository users;
    @Mock AuditService audit;
    @Mock AuthAccountRepository authAccounts;
    @Mock AccountTypeMasterRepository accountTypes;
    @Mock RefreshTokenRepository tokens;
    @InjectMocks AdminService service;

    AppUser applicant;
    UserApproval approval;
    AuthAccount auth;

    @BeforeEach
    void setup() {
        Role creator = Role.builder().roleCode(RoleCode.OFFICE_ADMIN_CREATER).roleName("Creator").build();
        applicant = AppUser.builder().id(10L).fullName("Test Applicant")
                .email("applicant@example.org").mobileNo("9876543210")
                .role(creator).officeType("ZONE").officeName("Sample Office").enabled(false).build();
        approval = UserApproval.builder().id(5L).user(applicant).status(ApprovalStatus.PENDING)
                .submittedAt(LocalDateTime.now()).build();
        auth = AuthAccount.builder().id(99L).employeeUserId(10L)
                .email("applicant@example.org").mobileNo("9876543210")
                .signupOtpVerified(false).enabled(false).build();
        lenient().when(approvals.findById(5L)).thenReturn(Optional.of(approval));
        lenient().when(users.findByEmail("admin@example.org"))
                .thenReturn(Optional.of(AppUser.builder().id(1L).email("admin@example.org").build()));
        lenient().when(authAccounts.findByEmployeeUserId(10L)).thenReturn(Optional.of(auth));
        lenient().when(accountTypes.findByRoleCodeAndActiveTrue(anyString())).thenReturn(Optional.empty());
    }

    @Test
    void normalApproveRequiresSignupOtp() {
        assertThrows(BusinessValidationException.class, () ->
                service.decideUserApproval(5L, new ApprovalDecisionRequest(ApprovalStatus.APPROVED, null), "admin@example.org"));
        assertEquals(ApprovalStatus.PENDING, approval.getStatus());
        assertFalse(applicant.isEnabled());
    }

    @Test
    void adminOtpOverrideApprovesWithoutPretendingToVerifyOtp() {
        service.approveWithoutOtp(5L, "admin@example.org");
        assertEquals(ApprovalStatus.APPROVED, approval.getStatus());
        assertTrue(approval.isOtpBypassed());
        assertFalse(auth.isSignupOtpVerified());
        assertTrue(applicant.isEnabled());
        assertTrue(auth.isEnabled());
    }

    @Test
    void verifiedSignupOtpCanUseNormalApproval() {
        auth.setSignupOtpVerified(true);
        service.decideUserApproval(5L, new ApprovalDecisionRequest(ApprovalStatus.APPROVED, null), "admin@example.org");
        assertEquals(ApprovalStatus.APPROVED, approval.getStatus());
        assertFalse(approval.isOtpBypassed());
    }

    @Test
    void rejectionDisablesAccountAndAllowsFreshApplicationLater() {
        service.decideUserApproval(5L, new ApprovalDecisionRequest(ApprovalStatus.REJECTED, null), "admin@example.org");
        assertEquals(ApprovalStatus.REJECTED, approval.getStatus());
        assertFalse(applicant.isEnabled());
        assertFalse(auth.isEnabled());
        verify(tokens).deleteByUser(applicant);
    }

    @Test
    void deletionIsSoftAndRemovesAccess() {
        applicant.setEnabled(true);
        auth.setEnabled(true);
        approval.setStatus(ApprovalStatus.APPROVED);
        service.deleteApproval(5L, "admin@example.org");
        assertEquals(ApprovalStatus.DELETED, approval.getStatus());
        assertFalse(applicant.isEnabled());
        assertFalse(auth.isEnabled());
        verify(approvals).save(approval);
        verify(approvals, never()).delete(any(UserApproval.class));
        verify(tokens).deleteByUser(applicant);
    }

    @Test
    void rejectedApprovalCannotBeDirectlyApproved() {
        approval.setStatus(ApprovalStatus.REJECTED);
        assertThrows(BusinessValidationException.class, () -> service.approveWithoutOtp(5L, "admin@example.org"));
    }
}
