package com.gov.ems;

import com.gov.ems.common.enums.ApprovalStatus;
import com.gov.ems.dto.admin.ApprovalDecisionRequest;
import com.gov.ems.dto.auth.SignupRequest;
import com.gov.ems.dto.auth.SignupResponse;
import com.gov.ems.entity.Department;
import com.gov.ems.exception.BusinessValidationException;
import com.gov.ems.repository.DepartmentRepository;
import com.gov.ems.repository.UserApprovalRepository;
import com.gov.ems.service.AdminService;
import com.gov.ems.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class OneDepartmentAdminRuleTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private AdminService adminService;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private UserApprovalRepository approvalRepository;

    private Department hrDept;

    @BeforeEach
    void setUp() {
        hrDept = departmentRepository.findByDepartmentCode("HR").orElseThrow();
    }

    @Test
    @DisplayName("Enforce One Department Admin Rule: Cannot approve 2nd Department Admin for same department")
    void testOneDepartmentAdminRuleEnforcement() {
        // 1. First HR Admin Signup
        SignupRequest req1 = SignupRequest.builder()
                .fullName("First HR Admin")
                .email("hr.admin1@ems.gov.in")
                .mobileNo("9876500001")
                .password("Admin@123")
                .departmentId(hrDept.getId())
                .build();
        SignupResponse res1 = authService.signup(req1);

        Long approvalId1 = approvalRepository.findByUserId(res1.getId()).orElseThrow().getId();

        // Super Admin approves 1st HR Admin
        ApprovalDecisionRequest approveReq = new ApprovalDecisionRequest(ApprovalStatus.APPROVED, "Approved first HR admin");
        adminService.decideUserApproval(approvalId1, approveReq, "admin@ems.gov.in");

        // 2. Second HR Admin Signup for SAME department
        SignupRequest req2 = SignupRequest.builder()
                .fullName("Second HR Admin")
                .email("hr.admin2@ems.gov.in")
                .mobileNo("9876500002")
                .password("Admin@123")
                .departmentId(hrDept.getId())
                .build();
        SignupResponse res2 = authService.signup(req2);

        Long approvalId2 = approvalRepository.findByUserId(res2.getId()).orElseThrow().getId();

        // Super Admin attempts to approve 2nd HR Admin -> MUST FAIL with BusinessValidationException
        BusinessValidationException ex = assertThrows(BusinessValidationException.class, () ->
                adminService.decideUserApproval(approvalId2, approveReq, "admin@ems.gov.in")
        );

        assertTrue(ex.getMessage().contains("already has an active Department Admin"));
    }
}
