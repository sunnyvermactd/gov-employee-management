package com.gov.ems.service;

import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.entity.*;
import com.gov.ems.master.entity.OfficeMaster;
import com.gov.ems.master.repository.AccountTypeMasterRepository;
import com.gov.ems.master.repository.OfficeMasterRepository;
import com.gov.ems.repository.*;
import com.gov.ems.security.UserPrincipal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class EmployeeTransferSanctionRemarksTest {
    @Mock EmployeeProfileRepository profiles;
    @Mock EmployeeTransferRepository transfers;
    @Mock EmployeeServiceHistoryRepository histories;
    @Mock AccountTypeMasterRepository accounts;
    @Mock OfficeMasterRepository offices;
    @Mock AppUserRepository users;
    @Mock DesignationRepository designations;
    @Mock AuditService audit;
    @InjectMocks EmployeeTransferService service;

    @Test
    void approvalCarriesSanctionAndAllFourReferencesIntoServiceHistory() {
        EmployeeProfile profile = EmployeeProfile.builder().id(7L).employeeCode("SU-0012")
                .designation("Senior Assistant").retirementDate(LocalDate.now().plusYears(2)).build();
        Designation designation = Designation.builder().id(5L).name("Senior Assistant").build();
        OfficeMaster destination = OfficeMaster.builder().id(9L).build();
        EmployeeTransfer transfer = EmployeeTransfer.builder().id(19L).employee(profile)
                .office(destination).officeName("New Office").officeType("UNIT")
                .sanctionNumber("SAN/2026/009").status("PENDING").build();
        for (String type : List.of("TRANSFER_ORDER", "MOVEMENT_ORDER", "RELEASE_ORDER", "JOINING_LETTER")) {
            transfer.getAttachments().add(EmployeeTransferAttachment.builder().transfer(transfer)
                    .documentType(type).storageKey("transfers/7/"+type+".pdf")
                    .fileName(type+".pdf").contentType("application/pdf").fileSize(12L).build());
        }
        when(profiles.findById(7L)).thenReturn(Optional.of(profile));
        when(histories.findByEmployeeIdAndToDateIsNull(7L)).thenReturn(Optional.empty());
        when(designations.findByNameIgnoreCaseAndActiveTrue("Senior Assistant"))
                .thenReturn(Optional.of(designation));
        when(users.findByEmployeeCode("SU-0012")).thenReturn(Optional.empty());
        service.applyApprovedTransfer(transfer, AppUser.builder().id(2L).build());
        ArgumentCaptor<EmployeeServiceHistory> captured = ArgumentCaptor.forClass(EmployeeServiceHistory.class);
        verify(histories).save(captured.capture());
        EmployeeServiceHistory saved = captured.getValue();
        assertEquals("SAN/2026/009", saved.getOrderNumber());
        assertEquals(19L, saved.getSourceTransferId());
        assertEquals("TRANSFER_ORDER.pdf", saved.getOrderCopyFileName());
        assertEquals("transfers/7/TRANSFER_ORDER.pdf", saved.getOrderCopyStorageKey());
        assertEquals(4, saved.getDocuments().size());
        assertTrue(saved.getDocuments().stream().allMatch(d -> d.getHistory() == saved));
        assertEquals("APPROVED", transfer.getStatus());
    }

    @Test
    void timelineIncludesEarlierReversionAndLatestApprovalForCreator() {
        AppUser creator = AppUser.builder().id(3L).email("creator@ems.gov.in").build();
        AppUser reviewer = AppUser.builder().id(4L).email("approver@ems.gov.in").build();
        EmployeeProfile profile = EmployeeProfile.builder().id(7L).build();
        EmployeeTransfer older = EmployeeTransfer.builder().id(11L).employee(profile)
                .maker(creator).approver(reviewer).officeType("UNIT").officeName("Guwahati")
                .remarks("Original request").revertMessage("Correct the movement order")
                .status("REVERTED").createdAt(LocalDateTime.of(2026,11,20,11,0))
                .decidedAt(LocalDateTime.of(2026,11,21,10,0)).build();
        EmployeeTransfer newest = EmployeeTransfer.builder().id(12L).employee(profile)
                .maker(creator).approver(reviewer).officeType("UNIT").officeName("Guwahati")
                .remarks("Revised documents attached").approvalRemarks("Sanction verified")
                .status("APPROVED").createdAt(LocalDateTime.of(2026,11,22,11,0))
                .decidedAt(LocalDateTime.of(2026,11,23,10,0)).build();
        when(transfers.findByEmployeeIdOrderByCreatedAtDesc(7L)).thenReturn(List.of(newest, older));
        UserPrincipal user = new UserPrincipal(3L,"creator@ems.gov.in","Creator",null,
                RoleCode.OFFICE_ADMIN_CREATER.name(),"UNIT","Digboi",true,true);
        List<EmployeeTransferService.RemarkItem> notes = service.remarkTimeline(List.of(newest), user).get(7L);
        assertEquals(4, notes.size());
        assertEquals("SUBMITTED", notes.get(0).action());
        assertEquals("REVERTED", notes.get(1).action());
        assertEquals("APPROVED", notes.get(3).action());
        assertEquals("Sanction verified", notes.get(3).message());
    }
}
