package com.gov.ems.config;

import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.entity.AppUser;
import com.gov.ems.entity.Department;
import com.gov.ems.entity.Role;
import com.gov.ems.repository.AppUserRepository;
import com.gov.ems.repository.DepartmentRepository;
import com.gov.ems.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Slf4j
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final RoleRepository roleRepository;
    private final DepartmentRepository departmentRepository;
    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        initRoles();
        initDepartments();
        initSuperAdmin();
    }

    private void initRoles() {
        for (RoleCode code : RoleCode.values()) {
            if (roleRepository.findByRoleCode(code).isEmpty()) {
                Role role = Role.builder()
                        .roleCode(code)
                        .roleName(code.name().replace("_", " "))
                        .active(true)
                        .build();
                roleRepository.save(role);
                log.info("Initialized Role: {}", code);
            }
        }
    }

    private void initDepartments() {
        List<Department> defaultDepts = List.of(
                Department.builder().departmentCode("HR").departmentName("Human Resources").description("HR Management & Payroll").active(true).build(),
                Department.builder().departmentCode("FIN").departmentName("Finance & Accounts").description("Financial Planning & Accounts").active(true).build(),
                Department.builder().departmentCode("IT").departmentName("Information Technology").description("IT Infrastructure & Software Development").active(true).build()
        );

        for (Department dept : defaultDepts) {
            if (!departmentRepository.existsByDepartmentCode(dept.getDepartmentCode())) {
                departmentRepository.save(dept);
                log.info("Initialized Department: {}", dept.getDepartmentName());
            }
        }
    }

    private void initSuperAdmin() {
        String adminEmail = "admin@ems.gov.in";
        if (userRepository.findByEmail(adminEmail).isEmpty()) {
            Role superAdminRole = roleRepository.findByRoleCode(RoleCode.SUPER_ADMIN).orElseThrow();

            AppUser superAdmin = AppUser.builder()
                    .fullName("System Administrator")
                    .email(adminEmail)
                    .mobileNo("9999999999")
                    .password(passwordEncoder.encode("Admin@123"))
                    .employeeCode("EMP-ADMIN-001")
                    .role(superAdminRole)
                    .enabled(true)
                    .accountLocked(false)
                    .failedLoginAttempts(0)
                    .build();

            userRepository.save(superAdmin);
            log.info("Initialized Super Admin User: {}", adminEmail);
        }
    }
}
