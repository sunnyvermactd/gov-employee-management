package com.gov.ems.service;

import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.entity.AppUser;
import com.gov.ems.entity.EmployeeProfile;
import com.gov.ems.entity.EmployeeTransfer;
import com.gov.ems.exception.BusinessValidationException;
import com.gov.ems.exception.UnauthorizedAccessException;
import com.gov.ems.master.entity.AccountTypeMaster;
import com.gov.ems.master.repository.AccountTypeMasterRepository;
import com.gov.ems.master.repository.OfficeMasterRepository;
import com.gov.ems.repository.AppUserRepository;
import com.gov.ems.repository.DesignationRepository;
import com.gov.ems.repository.EmployeeProfileRepository;
import com.gov.ems.repository.EmployeeServiceHistoryRepository;
import com.gov.ems.repository.EmployeeTransferRepository;
import com.gov.ems.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmployeeTransferRevertTest {
    @Mock EmployeeProfileRepository employees;
    @Mock EmployeeTransferRepository transfers;
    @Mock EmployeeServiceHistoryRepository histories;
    @Mock AccountTypeMasterRepository accountTypes;
    @Mock OfficeMasterRepository offices;
    @Mock AppUserRepository users;
    @Mock DesignationRepository designations;
    @Mock AuditService audit;
    @InjectMocks EmployeeTransferService service;

    private UserPrincipal superAdmin;
    private EmployeeTransfer transfer;

    @BeforeEach
    void setUp() {
        superAdmin = new UserPrincipal(1L, "admin@example.org", "Super Admin", null,
                RoleCode.SUPER_ADMIN.name(), null, null, true, true);
        transfer = EmployeeTransfer.builder().id(14L)
                .employee(EmployeeProfile.builder().id(7L).build())
                .status("PENDING")
                .officeType("UNIT").officeName("New Office")
                .accountType("OFFICE_ADMIN_APPROVER")
                .remarks("Original creator explanation")
                .build();
    }

    private void pendingTransferAndUser(Long reviewerId) {
        when(transfers.findForDecision(14L)).thenReturn(Optional.of(transfer));
        when(users.findById(reviewerId)).thenReturn(Optional.of(AppUser.builder().id(reviewerId).build()));
    }

    @Test
    void superAdminCanRevertWithMessageAndPreserveOriginalRequest() {
        pendingTransferAndUser(1L);
        assertEquals("REVERTED", service.decide(14L, "REVERTED", "  Correct movement order.  ", superAdmin));
        assertEquals("REVERTED", transfer.getStatus());
        assertEquals("Correct movement order.", transfer.getRevertMessage());
        assertEquals("Original creator explanation", transfer.getRemarks());
        assertNotNull(transfer.getDecidedAt());
        assertNotNull(transfer.getApprover());
        verify(transfers).save(transfer);
        verify(audit).logAction(eq("EMPLOYEE_TRANSFER"), eq(7L), any(), eq("admin@example.org"),
                eq("PENDING"), contains("Correct movement order."), contains("reverted"));
        verifyNoInteractions(histories); // Reversion must not change employee posting.
    }

    @Test
    void approvalCannotProceedWithoutSanctionNumber() {
        when(transfers.findForDecision(14L)).thenReturn(Optional.of(transfer));
        when(users.findById(1L)).thenReturn(Optional.of(AppUser.builder().id(1L).build()));
        BusinessValidationException ex = assertThrows(BusinessValidationException.class,
                () -> service.decide(14L, "APPROVED", "Checked", superAdmin));
        assertTrue(ex.getMessage().contains("Sanction Number"));
        verify(transfers, never()).save(any());
    }

    @Test
    void blankRevertMessageIsNotAccepted() {
        when(transfers.findForDecision(14L)).thenReturn(Optional.of(transfer));
        BusinessValidationException ex = assertThrows(BusinessValidationException.class,
                () -> service.decide(14L, "REVERTED", "   ", superAdmin));
        assertTrue(ex.getMessage().contains("message is required"));
        assertEquals("PENDING", transfer.getStatus());
        verify(transfers, never()).save(any());
    }

    @Test
    void revertMessageAbove1000CharactersIsNotAccepted() {
        when(transfers.findForDecision(14L)).thenReturn(Optional.of(transfer));
        assertThrows(BusinessValidationException.class,
                () -> service.decide(14L, "REVERTED", "a".repeat(1001), superAdmin));
        verify(transfers, never()).save(any());
    }

    @Test
    void legacyRejectDecisionIsDisabledEvenIfPostedDirectly() {
        when(transfers.findForDecision(14L)).thenReturn(Optional.of(transfer));
        assertThrows(BusinessValidationException.class,
                () -> service.decide(14L, "REJECTED", "reject", superAdmin));
        assertEquals("PENDING", transfer.getStatus());
        verify(transfers, never()).save(any());
    }

    @Test
    void cannotRevertAlreadyApprovedOrRevertedTransfer() {
        transfer.setStatus("APPROVED");
        when(transfers.findForDecision(14L)).thenReturn(Optional.of(transfer));
        assertThrows(BusinessValidationException.class,
                () -> service.decide(14L, "REVERTED", "Needs change", superAdmin));
        verify(transfers, never()).save(any());
    }

    @Test
    void approverInWrongOfficeCannotRevert() {
        UserPrincipal approver = new UserPrincipal(2L, "approver@example.org", "Approver", null,
                RoleCode.OFFICE_ADMIN_APPROVER.name(), "UNIT", "Different Office", true, true);
        when(transfers.findForDecision(14L)).thenReturn(Optional.of(transfer));
        assertThrows(UnauthorizedAccessException.class,
                () -> service.decide(14L, "REVERTED", "Fix documents", approver));
        verify(transfers, never()).save(any());
    }

    @Test
    void assignedOfficeApproverCanRevert() {
        UserPrincipal approver = new UserPrincipal(2L, "approver@example.org", "Approver", null,
                RoleCode.OFFICE_ADMIN_APPROVER.name(), "UNIT", "New Office", true, true);
        pendingTransferAndUser(2L);
        when(accountTypes.findByRoleCodeAndActiveTrue(RoleCode.OFFICE_ADMIN_APPROVER.name()))
                .thenReturn(Optional.of(AccountTypeMaster.builder().code("OFFICE_ADMIN_APPROVER").build()));
        assertEquals("REVERTED", service.decide(14L, "REVERTED", "Please update release order", approver));
        assertEquals("Please update release order", transfer.getRevertMessage());
    }

    @Test
    void creatorRoleCannotApproveOrRevert() {
        UserPrincipal creator = new UserPrincipal(3L, "creator@example.org", "Creator", null,
                RoleCode.OFFICE_ADMIN_CREATER.name(), "UNIT", "New Office", true, true);
        assertThrows(UnauthorizedAccessException.class,
                () -> service.decide(14L, "REVERTED", "Fix documents", creator));
        verifyNoInteractions(transfers);
    }
}
