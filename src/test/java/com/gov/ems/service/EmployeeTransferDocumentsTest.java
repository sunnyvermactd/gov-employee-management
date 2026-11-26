package com.gov.ems.service;

import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.dto.employee.EmployeeTransferRequest;
import com.gov.ems.entity.AppUser;
import com.gov.ems.entity.EmployeeProfile;
import com.gov.ems.entity.EmployeeTransfer;
import com.gov.ems.exception.BusinessValidationException;
import com.gov.ems.master.entity.AccountTypeMaster;
import com.gov.ems.master.entity.OfficeMaster;
import com.gov.ems.master.entity.OfficeTypeMaster;
import com.gov.ems.master.repository.AccountTypeMasterRepository;
import com.gov.ems.master.repository.OfficeMasterRepository;
import com.gov.ems.repository.AppUserRepository;
import com.gov.ems.repository.EmployeeProfileRepository;
import com.gov.ems.repository.EmployeeServiceHistoryRepository;
import com.gov.ems.repository.EmployeeTransferRepository;
import com.gov.ems.repository.DesignationRepository;
import com.gov.ems.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmployeeTransferDocumentsTest {
    @Mock EmployeeProfileRepository employees;
    @Mock EmployeeTransferRepository transfers;
    @Mock EmployeeServiceHistoryRepository histories;
    @Mock AccountTypeMasterRepository accountTypes;
    @Mock OfficeMasterRepository offices;
    @Mock AppUserRepository users;
    @Mock DesignationRepository designations;
    @Mock AuditService audit;
    @InjectMocks EmployeeTransferService service;

    @TempDir Path storage;
    private UserPrincipal admin;
    private EmployeeProfile employee;

    @BeforeEach
    void prepare() {
        admin = new UserPrincipal(1L, "admin@example.org", "Administrator", null,
                RoleCode.SUPER_ADMIN.name(), "ZONE", "Office One", true, true);
        employee = EmployeeProfile.builder().id(7L).employeeCode("EMP007")
                .officeType("ZONE").officeName("Office One").accountType("CREATOR").build();
        ReflectionTestUtils.setField(service, "storageRoot", storage.toString());
    }

    private MockMultipartFile pdf(String field) {
        return new MockMultipartFile(field, field + ".pdf", "application/pdf",
                "%PDF-1.7\nTest document".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
    }

    private EmployeeTransferRequest.EmployeeTransferRequestBuilder validRequest() {
        return EmployeeTransferRequest.builder().officeTypeCode("UNIT").officeId(6L)
                .sanctionNumber("SAN-2026-001")
                .transferOrder(pdf("transferOrder"))
                .movementOrder(pdf("movementOrder"))
                .releaseOrder(pdf("releaseOrder"));
    }

    private void mockRepositories() {
        when(employees.findById(7L)).thenReturn(Optional.of(employee));
        when(accountTypes.findByRoleCodeAndActiveTrue(RoleCode.OFFICE_ADMIN_APPROVER.name()))
                .thenReturn(Optional.of(AccountTypeMaster.builder()
                        .code("OFFICE_ADMIN_APPROVER").name("Office Admin Approver")
                        .roleCode(RoleCode.OFFICE_ADMIN_APPROVER.name()).active(true).build()));
        when(offices.findById(6L)).thenReturn(Optional.of(OfficeMaster.builder().id(6L)
                .officeName("New Office").officeType(OfficeTypeMaster.builder().code("UNIT").build())
                .active(true).build()));
        when(users.findById(1L)).thenReturn(Optional.of(AppUser.builder().id(1L).build()));
        when(transfers.save(any(EmployeeTransfer.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void transferMustHaveAllThreeOrders() {
        when(employees.findById(7L)).thenReturn(Optional.of(employee));
        EmployeeTransferRequest withoutRelease = validRequest().releaseOrder(null).build();
        BusinessValidationException error = assertThrows(BusinessValidationException.class,
                () -> service.createTransfer(7L, withoutRelease, admin));
        assertEquals("Release Order attachment is mandatory.", error.getMessage());
        verify(transfers, never()).save(any());
    }

    @Test
    void defaultAccountTypeIsApproverAndOptionalLetterCanBeAbsent() {
        mockRepositories();
        EmployeeTransfer transfer = service.createTransfer(7L, validRequest().build(), admin);
        assertEquals("OFFICE_ADMIN_APPROVER", transfer.getAccountType());
        assertEquals(3, transfer.getAttachments().size());
        assertEquals("transferOrder.pdf", transfer.getAttachmentFileName());
        assertNotNull(transfer.getAttachmentStorageKey());
        assertTrue(transfer.getAttachmentStorageKey().contains("transfers/7/"));
        assertTrue(transfer.getAttachments().stream().anyMatch(a -> a.getDocumentType().equals("TRANSFER_ORDER")));
        assertTrue(transfer.getAttachments().stream().anyMatch(a -> a.getDocumentType().equals("MOVEMENT_ORDER")));
        assertTrue(transfer.getAttachments().stream().anyMatch(a -> a.getDocumentType().equals("RELEASE_ORDER")));
        verify(accountTypes).findByRoleCodeAndActiveTrue(RoleCode.OFFICE_ADMIN_APPROVER.name());
    }

    @Test
    void joiningLetterIsSavedIfProvided() {
        mockRepositories();
        EmployeeTransfer transfer = service.createTransfer(7L,
                validRequest().joiningLetter(pdf("joiningLetter")).build(), admin);
        assertEquals(4, transfer.getAttachments().size());
        assertTrue(transfer.getAttachments().stream().anyMatch(a -> a.getDocumentType().equals("JOINING_LETTER")));
    }

    @Test
    void disallowFakePdfWithOnlyPdfMimeType() {
        when(employees.findById(7L)).thenReturn(Optional.of(employee));
        EmployeeTransferRequest request = validRequest()
                .transferOrder(new MockMultipartFile("transferOrder", "fake.pdf", "application/pdf",
                        "not a real PDF".getBytes())).build();
        assertThrows(BusinessValidationException.class,
                () -> service.createTransfer(7L, request, admin));
    }
}
