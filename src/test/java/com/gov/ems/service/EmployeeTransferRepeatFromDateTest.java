package com.gov.ems.service;

import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.dto.employee.EmployeeTransferRequest;
import com.gov.ems.entity.*;
import com.gov.ems.exception.BusinessValidationException;
import com.gov.ems.master.entity.AccountTypeMaster;
import com.gov.ems.master.entity.OfficeMaster;
import com.gov.ems.master.entity.OfficeTypeMaster;
import com.gov.ems.master.repository.AccountTypeMasterRepository;
import com.gov.ems.master.repository.OfficeMasterRepository;
import com.gov.ems.repository.*;
import com.gov.ems.security.UserPrincipal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class EmployeeTransferRepeatFromDateTest {
    @Mock EmployeeProfileRepository employees;
    @Mock EmployeeTransferRepository transfers;
    @Mock EmployeeServiceHistoryRepository histories;
    @Mock AccountTypeMasterRepository accountTypes;
    @Mock OfficeMasterRepository offices;
    @Mock AppUserRepository users;
    @Mock DesignationRepository designations;
    @Mock AuditService audit;
    @InjectMocks EmployeeTransferService service;
    @TempDir Path dir;

    private final UserPrincipal admin = new UserPrincipal(1L, "admin@example.org", "Super Admin", null,
            RoleCode.SUPER_ADMIN.name(), null, null, true, true);

    private EmployeeProfile employee() {
        return EmployeeProfile.builder().id(7L).employeeCode("SU-0012")
                .designation("Assistant").accountType("OFFICE_ADMIN_APPROVER")
                .officeType("UNIT").officeName("Digboi Unit")
                .dateOfBirth(LocalDate.of(1990, 1, 1))
                .retirementDate(LocalDate.of(2049, 12, 31)).build();
    }

    private void configureSubmission(EmployeeProfile profile) {
        ReflectionTestUtils.setField(service, "storageRoot", dir.toString());
        when(employees.findById(7L)).thenReturn(Optional.of(profile));
        when(accountTypes.findByRoleCodeAndActiveTrue(RoleCode.OFFICE_ADMIN_APPROVER.name()))
                .thenReturn(Optional.of(AccountTypeMaster.builder().code("OFFICE_ADMIN_APPROVER").build()));
        when(offices.findById(9L)).thenReturn(Optional.of(OfficeMaster.builder().id(9L)
                .active(true).officeType(OfficeTypeMaster.builder().code("UNIT").build())
                .officeName("Guwahati-A Unit").build()));
        when(users.findById(1L)).thenReturn(Optional.of(AppUser.builder().id(1L).build()));
        when(transfers.save(any(EmployeeTransfer.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private EmployeeTransferRequest request(LocalDate date) {
        byte[] pdf = "%PDF-1.7\nPDF".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        return EmployeeTransferRequest.builder().officeTypeCode("UNIT").officeId(9L)
                .sanctionNumber("SAN/009").fromDate(date)
                .transferOrder(new MockMultipartFile("transferOrder", "order.pdf", "application/pdf", pdf))
                .movementOrder(new MockMultipartFile("movementOrder", "movement.pdf", "application/pdf", pdf))
                .releaseOrder(new MockMultipartFile("releaseOrder", "release.pdf", "application/pdf", pdf))
                .build();
    }

    @Test
    void creatorCanTransferAgainAfterPastApprovalAndSelectDate() {
        configureSubmission(employee());
        LocalDate creatorDate = LocalDate.of(2026, 11, 24);
        EmployeeTransfer record = service.createTransfer(7L, request(creatorDate), admin);
        assertEquals("PENDING", record.getStatus());
        assertEquals(creatorDate, record.getRequestedFromDate());
        assertEquals(3, record.getAttachments().size());
        verify(transfers, never()).existsByEmployeeIdAndStatus(7L, "APPROVED");
    }

    @Test
    void blankCreatorFromDateDefaultsToSubmissionDate() {
        configureSubmission(employee());
        EmployeeTransfer record = service.createTransfer(7L, request(null), admin);
        assertEquals(LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")), record.getRequestedFromDate());
    }

    @Test
    void pendingTransferStillBlocksDuplicates() {
        when(employees.findById(7L)).thenReturn(Optional.of(employee()));
        when(transfers.existsByEmployeeIdAndStatus(7L, "PENDING")).thenReturn(true);
        assertThrows(BusinessValidationException.class, () -> service.createTransfer(7L, request(null), admin));
        verify(transfers, never()).save(any());
    }

    private EmployeeTransfer approvalFixture(LocalDate creatorDate) {
        return approvalFixture(creatorDate, Optional.empty());
    }

    private EmployeeTransfer approvalFixture(LocalDate creatorDate, Optional<EmployeeServiceHistory> currentPosting) {
        EmployeeProfile profile = employee();
        EmployeeTransfer pending = EmployeeTransfer.builder().id(31L).employee(profile)
                .status("PENDING").officeType("UNIT").officeName("Guwahati-A Unit")
                .sanctionNumber("SAN/009").requestedFromDate(creatorDate)
                .attachmentStorageKey("transfers/7/order.pdf")
                .attachmentFileName("transfer-order.pdf")
                .attachmentContentType("application/pdf").attachmentFileSize(24L)
                .office(OfficeMaster.builder().id(9L).build()).build();
        when(transfers.findForDecision(31L)).thenReturn(Optional.of(pending));
        when(users.findById(1L)).thenReturn(Optional.of(AppUser.builder().id(1L).build()));
        when(employees.findById(7L)).thenReturn(Optional.of(profile));
        when(histories.findByEmployeeIdAndToDateIsNull(7L)).thenReturn(currentPosting);
        when(designations.findByNameIgnoreCaseAndActiveTrue("Assistant"))
                .thenReturn(Optional.of(Designation.builder().name("Assistant").build()));
        when(users.findByEmployeeCode("SU-0012")).thenReturn(Optional.empty());
        return pending;
    }

    @Test
    void blankApproverDateUsesCreatorDateInServiceHistory() {
        LocalDate chosen = LocalDate.of(2026, 11, 24);
        EmployeeTransfer t = approvalFixture(chosen);
        assertEquals("APPROVED", service.decide(31L, "APPROVED", "Verified", null, admin));
        assertEquals(chosen, t.getApprovedFromDate());
        ArgumentCaptor<EmployeeServiceHistory> cap = ArgumentCaptor.forClass(EmployeeServiceHistory.class);
        verify(histories).save(cap.capture());
        assertEquals(chosen, cap.getValue().getFromDate());
        assertEquals("SAN/009", cap.getValue().getOrderNumber());
        assertEquals("transfer-order.pdf", cap.getValue().getOrderCopyFileName());
        assertEquals("transfers/7/order.pdf", cap.getValue().getOrderCopyStorageKey());
    }

    @Test
    void emptyApproverDateUsesOriginalSubmissionDateWhenCreatorDateWasMissing() {
        EmployeeTransfer t = approvalFixture(null);
        t.setCreatedAt(java.time.LocalDateTime.of(2026, 11, 21, 14, 30));
        assertEquals("APPROVED", service.decide(31L, "APPROVED", null, null, admin));
        assertEquals(LocalDate.of(2026, 11, 21), t.getApprovedFromDate());
        ArgumentCaptor<EmployeeServiceHistory> captured = ArgumentCaptor.forClass(EmployeeServiceHistory.class);
        verify(histories).save(captured.capture());
        assertEquals(LocalDate.of(2026, 11, 21), captured.getValue().getFromDate());
    }

    @Test
    void secondApprovedTransferRetainsOrderAndClosesPreviousPosting() {
        EmployeeServiceHistory previous = EmployeeServiceHistory.builder()
                .fromDate(LocalDate.of(2026, 11, 20))
                .orderNumber("OLD-SANCTION").build();
        EmployeeTransfer t = approvalFixture(LocalDate.of(2026, 11, 25), Optional.of(previous));
        assertEquals("APPROVED", service.decide(31L, "APPROVED", "Second transfer approved", null, admin));
        assertEquals(LocalDate.of(2026, 11, 24), previous.getToDate());
        ArgumentCaptor<EmployeeServiceHistory> captured = ArgumentCaptor.forClass(EmployeeServiceHistory.class);
        verify(histories, times(2)).save(captured.capture());
        EmployeeServiceHistory latest = captured.getAllValues().get(1);
        assertEquals("SAN/009", latest.getOrderNumber());
        assertEquals("transfers/7/order.pdf", latest.getOrderCopyStorageKey());
        assertEquals(LocalDate.of(2026, 11, 25), latest.getFromDate());
        assertEquals(31L, latest.getSourceTransferId());
        assertEquals("OLD-SANCTION", previous.getOrderNumber());
    }

    @Test
    void approvalCannotSucceedWithoutAnOrderCopy() {
        EmployeeTransfer t = EmployeeTransfer.builder().id(31L).employee(employee())
                .status("PENDING").sanctionNumber("SAN/009")
                .requestedFromDate(LocalDate.of(2026, 11, 25)).build();
        when(transfers.findForDecision(31L)).thenReturn(Optional.of(t));
        when(users.findById(1L)).thenReturn(Optional.of(AppUser.builder().id(1L).build()));
        BusinessValidationException error = assertThrows(BusinessValidationException.class,
                () -> service.decide(31L, "APPROVED", null, null, admin));
        assertTrue(error.getMessage().contains("Transfer Order copy"));
        verify(histories, never()).save(any(EmployeeServiceHistory.class));
    }

    @Test
    void approverOverrideWinsAndIsPreservedSeparately() {
        LocalDate chosen = LocalDate.of(2026, 11, 24);
        LocalDate override = LocalDate.of(2026, 11, 25);
        EmployeeTransfer t = approvalFixture(chosen);
        assertEquals("APPROVED", service.decide(31L, "APPROVED", null, override, admin));
        assertEquals(chosen, t.getRequestedFromDate());
        assertEquals(override, t.getApprovedFromDate());
        ArgumentCaptor<EmployeeServiceHistory> cap = ArgumentCaptor.forClass(EmployeeServiceHistory.class);
        verify(histories).save(cap.capture());
        assertEquals(override, cap.getValue().getFromDate());
    }
}
