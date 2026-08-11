package com.gov.ems;

import com.gov.ems.common.enums.ApprovalStatus;
import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.dto.auth.AuthResponse;
import com.gov.ems.dto.auth.SigninRequest;
import com.gov.ems.dto.auth.SignupRequest;
import com.gov.ems.dto.auth.SignupResponse;
import com.gov.ems.entity.AppUser;
import com.gov.ems.entity.Department;
import com.gov.ems.entity.Role;
import com.gov.ems.exception.AccountLockedException;
import com.gov.ems.exception.BusinessValidationException;
import com.gov.ems.exception.UnauthorizedAccessException;
import com.gov.ems.repository.AppUserRepository;
import com.gov.ems.repository.DepartmentRepository;
import com.gov.ems.repository.RoleRepository;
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
class AuthServiceTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private RoleRepository roleRepository;

    private Department testDept;

    @BeforeEach
    void setUp() {
        testDept = departmentRepository.findByDepartmentCode("IT").orElseThrow();
    }

    @Test
    @DisplayName("Signup creates pending approval user")
    void testSignupSuccess() {
        SignupRequest request = SignupRequest.builder()
                .fullName("Test Admin")
                .email("test.admin@ems.gov.in")
                .mobileNo("9876543210")
                .password("Admin@123")
                .departmentId(testDept.getId())
                .build();

        SignupResponse response = authService.signup(request);

        assertNotNull(response.getId());
        assertEquals(ApprovalStatus.PENDING, response.getStatus());

        AppUser user = userRepository.findByEmail("test.admin@ems.gov.in").orElseThrow();
        assertFalse(user.isEnabled());
        assertFalse(user.isAccountLocked());
    }

    @Test
    @DisplayName("Signup fails on duplicate email")
    void testDuplicateEmailSignup() {
        SignupRequest request = SignupRequest.builder()
                .fullName("Super Admin Duplicate")
                .email("admin@ems.gov.in") // Existing seeded admin email
                .mobileNo("9123456789")
                .password("Admin@123")
                .departmentId(testDept.getId())
                .build();

        assertThrows(BusinessValidationException.class, () -> authService.signup(request));
    }

    @Test
    @DisplayName("Signin succeeds for active user and generates JWT tokens")
    void testSigninSuccess() {
        SigninRequest signinRequest = new SigninRequest("admin@ems.gov.in", "Admin@123");
        AuthResponse response = authService.signin(signinRequest);

        assertNotNull(response.getAccessToken());
        assertNotNull(response.getRefreshToken());
        assertEquals("Bearer", response.getTokenType());
        assertEquals("admin@ems.gov.in", response.getUser().getEmail());
    }

    @Test
    @DisplayName("Signin locks account after 5 failed attempts")
    void testAccountLockingAfterFailedAttempts() {
        // Register and manually enable user for testing failed attempts
        SignupRequest request = SignupRequest.builder()
                .fullName("Lock Test User")
                .email("lock.user@ems.gov.in")
                .mobileNo("9988776655")
                .password("Admin@123")
                .departmentId(testDept.getId())
                .build();

        SignupResponse signupRes = authService.signup(request);
        AppUser user = userRepository.findById(signupRes.getId()).orElseThrow();
        user.setEnabled(true);
        userRepository.save(user);

        SigninRequest wrongPassword = new SigninRequest("lock.user@ems.gov.in", "Wrong@123");

        // 4 failed attempts
        for (int i = 0; i < 4; i++) {
            assertThrows(UnauthorizedAccessException.class, () -> authService.signin(wrongPassword));
        }

        // 5th failed attempt should lock account
        assertThrows(AccountLockedException.class, () -> authService.signin(wrongPassword));

        AppUser lockedUser = userRepository.findById(signupRes.getId()).orElseThrow();
        assertTrue(lockedUser.isAccountLocked());
    }
}
