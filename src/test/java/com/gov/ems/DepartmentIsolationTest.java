package com.gov.ems;

import com.gov.ems.dto.employee.EmployeeProfileRequest;
import com.gov.ems.dto.employee.EmployeeProfileResponse;
import com.gov.ems.entity.AppUser;
import com.gov.ems.entity.Department;
import com.gov.ems.exception.UnauthorizedAccessException;
import com.gov.ems.repository.AppUserRepository;
import com.gov.ems.repository.DepartmentRepository;
import com.gov.ems.security.UserPrincipal;
import com.gov.ems.service.EmployeeProfileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class DepartmentIsolationTest {

    @Autowired
    private EmployeeProfileService profileService;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private AppUserRepository userRepository;

    private Department itDept;
    private Department finDept;
    private AppUser adminUser;

    @BeforeEach
    void setUp() {
        itDept = departmentRepository.findByDepartmentCode("IT").orElseThrow();
        finDept = departmentRepository.findByDepartmentCode("FIN").orElseThrow();
        adminUser = userRepository.findByEmail("admin@ems.gov.in").orElseThrow();
    }

    @Test
    @DisplayName("Department Admin cannot access profiles of another department")
    void testDepartmentIsolationEnforcement() {
        // 1. Create employee profile in IT Department
        UserPrincipal superAdminPrincipal = new UserPrincipal(adminUser);

        EmployeeProfileRequest itEmpReq = EmployeeProfileRequest.builder()
                .fullName("IT Specialist")
                .designation("DevOps Engineer")
                .joiningDate(LocalDate.now())
                .build();

        EmployeeProfileResponse itEmp = profileService.createEmployeeProfile(itEmpReq, superAdminPrincipal);

        // 2. Create a simulated Finance Department Admin Principal
        AppUser finAdminUser = AppUser.builder()
                .id(999L)
                .fullName("Finance Admin")
                .email("fin.admin@ems.gov.in")
                .password("Password@123")
                .department(finDept)
                .role(adminUser.getRole()) // DEPARTMENT_ADMIN role structure
                .enabled(true)
                .build();

        UserPrincipal finAdminPrincipal = new UserPrincipal(finAdminUser) {
            @Override
            public String getRoleCode() { return "DEPARTMENT_ADMIN"; }
            @Override
            public Long getDepartmentId() { return finDept.getId(); }
        };

        // 3. Finance Admin attempts to view IT Employee Profile -> MUST FAIL
        assertThrows(UnauthorizedAccessException.class, () ->
                profileService.getEmployeeProfileById(itEmp.getId(), finAdminPrincipal)
        );
    }
}
