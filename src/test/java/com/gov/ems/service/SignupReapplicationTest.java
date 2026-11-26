package com.gov.ems.service;

import com.gov.ems.auth.entity.AuthAccount;
import com.gov.ems.auth.repository.AuthAccountRepository;
import com.gov.ems.auth.repository.OtpChallengeRepository;
import com.gov.ems.common.enums.ApprovalStatus;
import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.dto.auth.SignupRequest;
import com.gov.ems.entity.AppUser;
import com.gov.ems.entity.Role;
import com.gov.ems.entity.UserApproval;
import com.gov.ems.exception.BusinessValidationException;
import com.gov.ems.master.entity.OfficeMaster;
import com.gov.ems.master.entity.OfficeTypeMaster;
import com.gov.ems.master.repository.DepartmentDesignationRepository;
import com.gov.ems.master.repository.OfficeMasterRepository;
import com.gov.ems.master.service.SignupMasterService;
import com.gov.ems.notification.NotificationClient;
import com.gov.ems.repository.*;
import com.gov.ems.security.JwtUtils;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SignupReapplicationTest {
    @Mock AppUserRepository users;
    @Mock RoleRepository roles;
    @Mock UserApprovalRepository approvals;
    @Mock RefreshTokenRepository tokens;
    @Mock PasswordEncoder passwords;
    @Mock JwtUtils jwt;
    @Mock AuditService audit;
    @Mock AuthAccountRepository authAccounts;
    @Mock OtpChallengeRepository challenges;
    @Mock OtpService otpService;
    @Mock AuthAuditService authAudit;
    @Mock NotificationClient notifications;
    @Mock SignupMasterService masters;
    @Mock OfficeMasterRepository offices;
    @Mock DepartmentDesignationRepository designations;
    @Mock HttpServletRequest httpRequest;
    @InjectMocks AuthService service;

    final String email = "applicant@example.org";
    final String mobile = "9876543210";
    AppUser existing;
    AuthAccount auth;
    UserApproval approval;
    SignupRequest request;

    @BeforeEach
    void setup() {
        Role role = Role.builder().roleCode(RoleCode.OFFICE_ADMIN_CREATER).roleName("Creator").build();
        existing = AppUser.builder().id(10L).fullName("Old Name").email(email)
                .mobileNo(mobile).role(role).enabled(false).build();
        auth = AuthAccount.builder().id(20L).employeeUserId(10L).email(email)
                .mobileNo(mobile).signupOtpVerified(true).enabled(false).build();
        approval = UserApproval.builder().id(30L).user(existing).status(ApprovalStatus.REJECTED)
                .otpBypassed(true).build();
        request = SignupRequest.builder().fullName("New Name").email(email).mobileNo(mobile)
                .password("Test123!").confirmPassword("Test123!")
                .officeType("ZONE").officeName("Sample Office").build();
        lenient().when(httpRequest.getRemoteAddr()).thenReturn("127.0.0.1");
        lenient().when(users.findByEmailIgnoreCase(email)).thenReturn(Optional.of(existing));
        lenient().when(users.findByMobileNo(mobile)).thenReturn(Optional.of(existing));
        lenient().when(authAccounts.findByEmailIgnoreCase(email)).thenReturn(Optional.of(auth));
        lenient().when(authAccounts.findByMobileNo(mobile)).thenReturn(Optional.of(auth));
        lenient().when(authAccounts.findByEmployeeUserId(10L)).thenReturn(Optional.of(auth));
        lenient().when(approvals.findByUserId(10L)).thenReturn(Optional.of(approval));
        lenient().when(offices.findByOfficeType_CodeAndOfficeNameAndActiveTrue("ZONE", "Sample Office"))
                .thenReturn(Optional.of(OfficeMaster.builder().officeName("Sample Office")
                        .officeType(OfficeTypeMaster.builder().code("ZONE").build()).build()));
        lenient().when(roles.findByRoleCode(RoleCode.OFFICE_ADMIN_CREATER)).thenReturn(Optional.of(role));
        lenient().when(passwords.encode("Test123!")).thenReturn("new-hashed-password");
    }

    @Test
    void pendingApplicationBlocksSecondSubmissionBeforeOtherProcessing() {
        approval.setStatus(ApprovalStatus.PENDING);
        BusinessValidationException e = assertThrows(BusinessValidationException.class,
                () -> service.signup(request, httpRequest));
        assertTrue(e.getMessage().contains("pending for approval by the Admin"));
        verifyNoInteractions(otpService);
    }

    @Test
    void approvedApplicationCannotBeOverwrittenBySignup() {
        approval.setStatus(ApprovalStatus.APPROVED);
        assertThrows(BusinessValidationException.class, () -> service.signup(request, httpRequest));
        verifyNoInteractions(otpService);
    }

    @Test
    void rejectedApplicantCanReapplyWithFreshOtp() {
        when(users.save(existing)).thenReturn(existing);
        when(authAccounts.save(auth)).thenReturn(auth);
        service.signup(request, httpRequest);
        assertEquals(ApprovalStatus.PENDING, approval.getStatus());
        assertFalse(approval.isOtpBypassed());
        assertFalse(auth.isSignupOtpVerified());
        assertEquals("New Name", existing.getFullName());
        assertEquals("new-hashed-password", auth.getPasswordHash());
        assertFalse(existing.isEnabled());
        assertNotNull(approval.getSubmittedAt());
        verify(challenges).deleteAllByAccountIdForReapplication(20L);
        verify(tokens).deleteByUser(existing);
        verify(otpService).send(auth, "SIGNUP", "127.0.0.1", "SMS");
    }

    @Test
    void deletedApplicantCanReapply() {
        approval.setStatus(ApprovalStatus.DELETED);
        when(users.save(existing)).thenReturn(existing);
        when(authAccounts.save(auth)).thenReturn(auth);
        service.signup(request, httpRequest);
        assertEquals(ApprovalStatus.PENDING, approval.getStatus());
    }

    @Test
    void previousHardDeleteCanRecreateApproval() {
        when(approvals.findByUserId(10L)).thenReturn(Optional.empty());
        when(users.save(existing)).thenReturn(existing);
        when(authAccounts.save(auth)).thenReturn(auth);
        service.signup(request, httpRequest);
        verify(approvals).save(argThat(a -> a.getStatus() == ApprovalStatus.PENDING && a.getUser().getId().equals(10L)));
    }

    @Test
    void rejectedApplicantCanReapplyWhenAuthMobileIsStaleAndRepairAuthContacts() {
        when(authAccounts.save(auth)).thenReturn(auth);
        auth.setMobileNo("9998887776");
        when(authAccounts.findByMobileNo(mobile)).thenReturn(Optional.empty());
        service.signup(request, httpRequest);
        assertEquals(mobile, auth.getMobileNo());
        assertEquals(email, auth.getEmail());
        assertEquals(ApprovalStatus.PENDING, approval.getStatus());
        verify(otpService).send(auth, "SIGNUP", "127.0.0.1", "SMS");
    }

    @Test
    void deletedApplicantCanReapplyWhenAuthRecordIsMissing() {
        approval.setStatus(ApprovalStatus.DELETED);
        when(authAccounts.findByEmailIgnoreCase(email)).thenReturn(Optional.empty());
        when(authAccounts.findByMobileNo(mobile)).thenReturn(Optional.empty());
        when(authAccounts.findByEmployeeUserId(10L)).thenReturn(Optional.empty());
        when(authAccounts.save(any(AuthAccount.class))).thenAnswer(invocation -> {
            AuthAccount restored = invocation.getArgument(0);
            restored.setId(55L);
            return restored;
        });
        service.signup(request, httpRequest);
        assertEquals(ApprovalStatus.PENDING, approval.getStatus());
        verify(otpService).send(argThat(account ->
                account.getId().equals(55L)
                && account.getEmployeeUserId().equals(10L)
                && account.getMobileNo().equals(mobile)), eq("SIGNUP"), eq("127.0.0.1"), eq("SMS"));
        verify(challenges, never()).deleteAllByAccountIdForReapplication(anyLong());
    }

    @Test
    void authenticationAccountOwnedByDifferentUserCannotBeReused() {
        when(authAccounts.findByEmailIgnoreCase(email)).thenReturn(Optional.of(
                AuthAccount.builder().id(99L).employeeUserId(88L).build()));
        BusinessValidationException exception = assertThrows(BusinessValidationException.class,
                () -> service.signup(request, httpRequest));
        assertTrue(exception.getMessage().contains("different authentication account"));
        verifyNoInteractions(otpService);
    }

    @Test
    void changedMobileShowsFullRegisteredNumberForRejectedApplicant() {
        request.setMobileNo("1112223334");
        when(users.findByMobileNo("1112223334")).thenReturn(Optional.empty());
        BusinessValidationException exception = assertThrows(BusinessValidationException.class,
                () -> service.signup(request, httpRequest));
        assertTrue(exception.getMessage().contains("original registered email and mobile"));
        assertTrue(exception.getMessage().contains("Registered mobile number: 9876543210"));
        assertFalse(exception.getMessage().contains("1112223334"));
        verifyNoInteractions(otpService);
    }

    @Test
    void changedMobileShowsFullRegisteredNumberForDeletedApplicant() {
        approval.setStatus(ApprovalStatus.DELETED);
        request.setMobileNo("1112223334");
        when(users.findByMobileNo("1112223334")).thenReturn(Optional.empty());
        BusinessValidationException exception = assertThrows(BusinessValidationException.class,
                () -> service.signup(request, httpRequest));
        assertTrue(exception.getMessage().contains("Registered mobile number: 9876543210"));
        assertFalse(exception.getMessage().contains("1112223334"));
    }

    @Test
    void pendingApplicationDoesNotRevealMobileWhenSubmittedMobileDiffers() {
        approval.setStatus(ApprovalStatus.PENDING);
        when(users.findByMobileNo(mobile)).thenReturn(Optional.empty());
        BusinessValidationException exception = assertThrows(BusinessValidationException.class,
                () -> service.signup(request, httpRequest));
        assertFalse(exception.getMessage().contains("Registered mobile number"));
        assertFalse(exception.getMessage().contains("3210"));
    }

    @Test
    void conflictingAccountsDoNotRevealEitherMobile() {
        when(users.findByMobileNo(mobile)).thenReturn(Optional.of(AppUser.builder()
                .id(99L).mobileNo("1234567890").build()));
        BusinessValidationException exception = assertThrows(BusinessValidationException.class,
                () -> service.signup(request, httpRequest));
        assertFalse(exception.getMessage().contains("Registered mobile number"));
        assertFalse(exception.getMessage().contains("3210"));
        assertFalse(exception.getMessage().contains("7890"));
    }

    @Test
    void authOnlyIdentityNeverCreatesAnotherAppUser() {
        when(users.findByEmailIgnoreCase(email)).thenReturn(Optional.empty());
        when(users.findByMobileNo(mobile)).thenReturn(Optional.empty());
        BusinessValidationException exception = assertThrows(BusinessValidationException.class,
                () -> service.signup(request, httpRequest));
        assertTrue(exception.getMessage().contains("authentication system"));
        verify(users, never()).save(any(AppUser.class));
    }

    @Test
    void pendingStatusIsCheckedBeforeAuthRecordConsistency() {
        approval.setStatus(ApprovalStatus.PENDING);
        when(authAccounts.findByEmailIgnoreCase(email)).thenReturn(Optional.empty());
        when(authAccounts.findByMobileNo(mobile)).thenReturn(Optional.empty());
        BusinessValidationException exception = assertThrows(BusinessValidationException.class,
                () -> service.signup(request, httpRequest));
        assertTrue(exception.getMessage().contains("pending for approval by the Admin"));
    }

    @Test
    void emailFromOneAccountAndMobileFromAnotherIsNotAllowed() {
        when(users.findByMobileNo(mobile)).thenReturn(Optional.of(AppUser.builder().id(99L).build()));
        assertThrows(BusinessValidationException.class, () -> service.signup(request, httpRequest));
        verifyNoInteractions(otpService);
    }
}
