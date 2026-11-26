package com.gov.ems.service;

import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.dto.employee.EmployeeTransferRequest;
import com.gov.ems.entity.EmployeeProfile;
import com.gov.ems.entity.EmployeeTransfer;
import com.gov.ems.exception.BusinessValidationException;
import com.gov.ems.master.repository.AccountTypeMasterRepository;
import com.gov.ems.master.repository.OfficeMasterRepository;
import com.gov.ems.repository.*;
import com.gov.ems.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmployeeTransferLatestStatusTest {
    @Mock EmployeeProfileRepository employees;
    @Mock EmployeeTransferRepository transfers;
    @Mock EmployeeServiceHistoryRepository histories;
    @Mock AccountTypeMasterRepository accountTypes;
    @Mock OfficeMasterRepository offices;
    @Mock AppUserRepository users;
    @Mock DesignationRepository designations;
    @Mock AuditService audit;
    @InjectMocks EmployeeTransferService service;

    private UserPrincipal creator;
    private UserPrincipal approver;
    private UserPrincipal admin;

    @BeforeEach
    void setUp() {
        creator = new UserPrincipal(3L, "maker@example.org", "Creator", null,
                RoleCode.OFFICE_ADMIN_CREATER.name(), "UNIT", "Digboi Unit", true, true);
        approver = new UserPrincipal(4L, "checker@example.org", "Approver", null,
                RoleCode.OFFICE_ADMIN_APPROVER.name(), "UNIT", "Guwahati-A Unit", true, true);
        admin = new UserPrincipal(1L, "admin@example.org", "Super Admin", null,
                RoleCode.SUPER_ADMIN.name(), null, null, true, true);
    }

    @Test
    void creatorHistoryUsesOnlyLatestRequestPerEmployee() {
        EmployeeTransfer latest = EmployeeTransfer.builder().id(22L).status("PENDING").build();
        when(transfers.findLatestByMaker(3L)).thenReturn(List.of(latest));
        assertEquals(List.of(latest), service.recentHistory(creator));
        verify(transfers).findLatestByMaker(3L);
        verify(transfers, never()).findByMakerIdOrderByCreatedAtDesc(anyLong());
    }

    @Test
    void approverHistoryUsesLatestGloballyBeforeOfficeFilter() {
        EmployeeTransfer latest = EmployeeTransfer.builder().id(31L).status("REVERTED").build();
        when(transfers.findLatestByDestinationOffice("UNIT", "Guwahati-A Unit"))
                .thenReturn(List.of(latest));
        assertEquals(List.of(latest), service.recentHistory(approver));
        verify(transfers).findLatestByDestinationOffice("UNIT", "Guwahati-A Unit");
    }

    @Test
    void superAdminHistoryUsesLatestPerEmployee() {
        EmployeeTransfer latest = EmployeeTransfer.builder().id(31L).status("APPROVED").build();
        when(transfers.findLatestPerEmployee()).thenReturn(List.of(latest));
        assertEquals(List.of(latest), service.recentHistory(admin));
    }

    @Test
    void approvedIdsAreReturnedForTransferButtonVisibility() {
        List<EmployeeProfile> candidates = List.of(EmployeeProfile.builder().id(7L).build(),
                EmployeeProfile.builder().id(8L).build());
        when(transfers.findApprovedEmployeeIds(List.of(7L, 8L))).thenReturn(List.of(7L));
        assertEquals(Set.of(7L), service.approvedEmployeeIds(candidates));
    }

    @Test
    void emptySearchDoesNotQueryApprovedIds() {
        assertTrue(service.approvedEmployeeIds(List.of()).isEmpty());
        verifyNoInteractions(transfers);
    }

    @Test
    void previouslyApprovedTransferDoesNotBlockASecondRequest() {
        EmployeeProfile employee = EmployeeProfile.builder().id(7L)
                .officeType("UNIT").officeName("Digboi Unit").build();
        when(employees.findById(7L)).thenReturn(Optional.of(employee));
        // This incomplete request should fail on its missing sanction number, NOT on a prior approval.
        BusinessValidationException error = assertThrows(BusinessValidationException.class,
                () -> service.createTransfer(7L, EmployeeTransferRequest.builder().build(), admin));
        assertTrue(error.getMessage().contains("Sanction Number"));
        verify(transfers, never()).existsByEmployeeIdAndStatus(7L, "APPROVED");
    }

    @Test
    void approverChecksCurrentPendingRequestRatherThanAllPastApprovals() {
        EmployeeTransfer pending = EmployeeTransfer.builder().id(30L)
                .employee(EmployeeProfile.builder().id(7L).build())
                .status("PENDING").officeType("UNIT").officeName("Guwahati-A Unit").build();
        when(transfers.findForDecision(30L)).thenReturn(Optional.of(pending));
        when(users.findById(1L)).thenReturn(Optional.of(com.gov.ems.entity.AppUser.builder().id(1L).build()));
        BusinessValidationException error = assertThrows(BusinessValidationException.class,
                () -> service.decide(30L, "APPROVED", null, admin));
        assertTrue(error.getMessage().contains("Sanction Number"));
        verify(transfers, never()).existsByEmployeeIdAndStatus(7L, "APPROVED");
    }

    @Test
    void pendingIdsControlTransferButtonVisibility() {
        List<EmployeeProfile> candidates = List.of(EmployeeProfile.builder().id(7L).build(),
                EmployeeProfile.builder().id(8L).build());
        when(transfers.findPendingEmployeeIds(List.of(7L, 8L))).thenReturn(List.of(8L));
        assertEquals(Set.of(8L), service.pendingEmployeeIds(candidates));
        assertTrue(service.pendingEmployeeIds(List.of()).isEmpty());
    }

    @Test
    void pendingListUsesLatestRequestOnly() {
        EmployeeTransfer latest = EmployeeTransfer.builder().id(30L).status("PENDING").build();
        when(transfers.findLatestByStatus("PENDING")).thenReturn(List.of(latest));
        assertEquals(List.of(latest), service.pending(admin));
    }

    @Test
    void departmentAndSuperAdminSeeOnlyLatestCompletedRequests() {
        EmployeeTransfer latest = EmployeeTransfer.builder().id(30L).status("APPROVED").build();
        when(transfers.findLatestApprovedSince(any())).thenReturn(List.of(latest));
        assertEquals(List.of(latest), service.completedLast30Days(admin));
    }
}
