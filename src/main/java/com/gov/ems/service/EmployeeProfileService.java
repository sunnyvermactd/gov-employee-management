package com.gov.ems.service;

import com.gov.ems.common.enums.ApprovalStatus;
import com.gov.ems.common.enums.AuditAction;
import com.gov.ems.common.enums.EmploymentStatus;
import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.dto.admin.DashboardStatsDto;
import com.gov.ems.dto.employee.EmployeeProfileRequest;
import com.gov.ems.dto.employee.EmployeeProfileResponse;
import com.gov.ems.entity.*;
import com.gov.ems.exception.BusinessValidationException;
import com.gov.ems.exception.ResourceNotFoundException;
import com.gov.ems.exception.UnauthorizedAccessException;
import com.gov.ems.repository.*;
import com.gov.ems.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class EmployeeProfileService {

    private final EmployeeProfileRepository employeeProfileRepository;
    private final EmployeeProfileApprovalRepository profileApprovalRepository;
    private final DepartmentRepository departmentRepository;
    private final AppUserRepository userRepository;
    private final AuditService auditService;

    @Transactional
    public EmployeeProfileResponse createEmployeeProfile(EmployeeProfileRequest request, UserPrincipal userPrincipal) {
        Long departmentId;

        // ENFORCE DEPARTMENT ISOLATION: Department Admin ALWAYS uses their own department
        if (RoleCode.DEPARTMENT_ADMIN.name().equals(userPrincipal.getRoleCode())) {
            departmentId = userPrincipal.getDepartmentId();
            if (departmentId == null) {
                throw new BusinessValidationException("Department Admin is not associated with any department.");
            }
        } else {
            // Super Admin can create for user's department or default department
            departmentId = userPrincipal.getDepartmentId() != null ? userPrincipal.getDepartmentId() : 1L;
        }

        Department department = departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found with ID: " + departmentId));

        if (StringUtils.hasText(request.getEmail()) && employeeProfileRepository.existsByEmail(request.getEmail())) {
            throw new BusinessValidationException("Employee profile with this email already exists.");
        }
        if (StringUtils.hasText(request.getMobileNo()) && employeeProfileRepository.existsByMobileNo(request.getMobileNo())) {
            throw new BusinessValidationException("Employee profile with this mobile number already exists.");
        }

        AppUser currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Current user not found"));

        String employeeCode = generateEmployeeCode(department.getDepartmentCode());

        EmployeeProfile profile = EmployeeProfile.builder()
                .employeeCode(employeeCode)
                .fullName(request.getFullName())
                .dateOfBirth(request.getDateOfBirth())
                .gender(request.getGender())
                .mobileNo(request.getMobileNo())
                .email(request.getEmail())
                .designation(request.getDesignation())
                .department(department)
                .joiningDate(request.getJoiningDate())
                .employeeType(request.getEmployeeType())
                .address(request.getAddress())
                .district(request.getDistrict())
                .state(request.getState())
                .pinCode(request.getPinCode())
                .emergencyContact(request.getEmergencyContact())
                .employmentStatus(request.getEmploymentStatus() != null ? request.getEmploymentStatus() : EmploymentStatus.ACTIVE)
                .createdBy(currentUser)
                .updatedBy(currentUser)
                .build();

        profile = employeeProfileRepository.save(profile);

        // Create Profile Approval record
        EmployeeProfileApproval approval = EmployeeProfileApproval.builder()
                .employeeProfile(profile)
                .status(ApprovalStatus.APPROVED)
                .remarks("Profile created by " + userPrincipal.getRoleCode())
                .approvedBy(currentUser)
                .approvedAt(profile.getCreatedAt())
                .build();

        profileApprovalRepository.save(approval);

        auditService.logAction("EMPLOYEE", profile.getId(), AuditAction.PROFILE_CREATED, userPrincipal.getEmail(),
                null, profile.getEmployeeCode(), "Employee profile created for: " + profile.getFullName());

        return mapToProfileResponse(profile, approval.getStatus());
    }

    @Transactional(readOnly = true)
    public Page<EmployeeProfileResponse> getEmployeeProfiles(UserPrincipal userPrincipal, String keyword, Pageable pageable) {
        Page<EmployeeProfile> profiles;

        if (RoleCode.SUPER_ADMIN.name().equals(userPrincipal.getRoleCode())) {
            if (StringUtils.hasText(keyword)) {
                profiles = employeeProfileRepository.searchAllByKeyword(keyword, pageable);
            } else {
                profiles = employeeProfileRepository.findAll(pageable);
            }
        } else {
            // STRICT DEPARTMENT RESTRICTION FOR DEPARTMENT ADMIN
            Long departmentId = userPrincipal.getDepartmentId();
            if (departmentId == null) {
                throw new UnauthorizedAccessException("You are not associated with any department.");
            }

            if (StringUtils.hasText(keyword)) {
                profiles = employeeProfileRepository.searchByDepartmentAndKeyword(departmentId, keyword, pageable);
            } else {
                profiles = employeeProfileRepository.findByDepartmentId(departmentId, pageable);
            }
        }

        return profiles.map(p -> {
            ApprovalStatus status = profileApprovalRepository.findByEmployeeProfileId(p.getId())
                    .map(EmployeeProfileApproval::getStatus)
                    .orElse(ApprovalStatus.APPROVED);
            return mapToProfileResponse(p, status);
        });
    }

    @Transactional(readOnly = true)
    public EmployeeProfileResponse getEmployeeProfileById(Long id, UserPrincipal userPrincipal) {
        EmployeeProfile profile = employeeProfileRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found with ID: " + id));

        // ENFORCE DEPARTMENT ISOLATION CHECK
        validateDepartmentAccess(profile, userPrincipal);

        ApprovalStatus status = profileApprovalRepository.findByEmployeeProfileId(profile.getId())
                .map(EmployeeProfileApproval::getStatus)
                .orElse(ApprovalStatus.APPROVED);

        return mapToProfileResponse(profile, status);
    }

    @Transactional
    public EmployeeProfileResponse updateEmployeeProfile(Long id, EmployeeProfileRequest request, UserPrincipal userPrincipal) {
        EmployeeProfile profile = employeeProfileRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found with ID: " + id));

        // ENFORCE DEPARTMENT ISOLATION CHECK
        validateDepartmentAccess(profile, userPrincipal);

        AppUser currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Current user not found"));

        profile.setFullName(request.getFullName());
        profile.setDateOfBirth(request.getDateOfBirth());
        profile.setGender(request.getGender());
        profile.setMobileNo(request.getMobileNo());
        profile.setEmail(request.getEmail());
        profile.setDesignation(request.getDesignation());
        profile.setJoiningDate(request.getJoiningDate());
        profile.setEmployeeType(request.getEmployeeType());
        profile.setAddress(request.getAddress());
        profile.setDistrict(request.getDistrict());
        profile.setState(request.getState());
        profile.setPinCode(request.getPinCode());
        profile.setEmergencyContact(request.getEmergencyContact());
        if (request.getEmploymentStatus() != null) {
            profile.setEmploymentStatus(request.getEmploymentStatus());
        }
        profile.setUpdatedBy(currentUser);

        profile = employeeProfileRepository.save(profile);

        auditService.logAction("EMPLOYEE", profile.getId(), AuditAction.PROFILE_UPDATED, userPrincipal.getEmail(),
                null, profile.getEmployeeCode(), "Employee profile updated for: " + profile.getFullName());

        ApprovalStatus status = profileApprovalRepository.findByEmployeeProfileId(profile.getId())
                .map(EmployeeProfileApproval::getStatus)
                .orElse(ApprovalStatus.APPROVED);

        return mapToProfileResponse(profile, status);
    }

    @Transactional
    public void deleteEmployeeProfile(Long id, UserPrincipal userPrincipal) {
        EmployeeProfile profile = employeeProfileRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found with ID: " + id));

        // ENFORCE DEPARTMENT ISOLATION CHECK
        validateDepartmentAccess(profile, userPrincipal);

        profileApprovalRepository.findByEmployeeProfileId(profile.getId())
                .ifPresent(profileApprovalRepository::delete);

        employeeProfileRepository.delete(profile);

        auditService.logAction("EMPLOYEE", id, AuditAction.PROFILE_REJECTED, userPrincipal.getEmail(),
                profile.getEmployeeCode(), null, "Employee profile deleted for: " + profile.getFullName());
    }

    @Transactional(readOnly = true)
    public DashboardStatsDto getDashboardStats(UserPrincipal userPrincipal) {
        long total;
        long active;
        long pending = 0;
        List<EmployeeProfile> recentList;

        if (RoleCode.SUPER_ADMIN.name().equals(userPrincipal.getRoleCode())) {
            total = employeeProfileRepository.count();
            active = employeeProfileRepository.countByEmploymentStatus(EmploymentStatus.ACTIVE);
            recentList = employeeProfileRepository.findTop5ByOrderByCreatedAtDesc();
        } else {
            Long departmentId = userPrincipal.getDepartmentId();
            if (departmentId == null) {
                return DashboardStatsDto.builder()
                        .totalEmployees(0)
                        .activeEmployees(0)
                        .pendingProfiles(0)
                        .completedProfiles(0)
                        .departmentName("N/A")
                        .recentEmployees(List.of())
                        .build();
            }

            total = employeeProfileRepository.countByDepartmentId(departmentId);
            active = employeeProfileRepository.countByDepartmentIdAndEmploymentStatus(departmentId, EmploymentStatus.ACTIVE);
            recentList = employeeProfileRepository.findTop5ByDepartmentIdOrderByCreatedAtDesc(departmentId);
        }

        List<EmployeeProfileResponse> recentDtos = recentList.stream()
                .map(p -> mapToProfileResponse(p, ApprovalStatus.APPROVED))
                .collect(Collectors.toList());

        return DashboardStatsDto.builder()
                .totalEmployees(total)
                .activeEmployees(active)
                .pendingProfiles(pending)
                .completedProfiles(total - pending)
                .departmentId(userPrincipal.getDepartmentId())
                .departmentName(userPrincipal.getDepartmentName() != null ? userPrincipal.getDepartmentName() : "All Departments")
                .recentEmployees(recentDtos)
                .build();
    }

    private void validateDepartmentAccess(EmployeeProfile profile, UserPrincipal userPrincipal) {
        if (RoleCode.SUPER_ADMIN.name().equals(userPrincipal.getRoleCode())) {
            return; // Super Admin can access all profiles
        }

        Long userDeptId = userPrincipal.getDepartmentId();
        if (userDeptId == null || profile.getDepartment() == null ||
                !profile.getDepartment().getId().equals(userDeptId)) {
            throw new UnauthorizedAccessException(
                    "Access Denied: You are not authorized to access employee profiles belonging to other departments."
            );
        }
    }

    private String generateEmployeeCode(String deptCode) {
        long count = employeeProfileRepository.count();
        return String.format("EMP-%s-%04d", deptCode.toUpperCase(), count + 1);
    }

    private EmployeeProfileResponse mapToProfileResponse(EmployeeProfile p, ApprovalStatus approvalStatus) {
        return EmployeeProfileResponse.builder()
                .id(p.getId())
                .employeeCode(p.getEmployeeCode())
                .fullName(p.getFullName())
                .dateOfBirth(p.getDateOfBirth())
                .gender(p.getGender())
                .mobileNo(p.getMobileNo())
                .email(p.getEmail())
                .designation(p.getDesignation())
                .departmentId(p.getDepartment() != null ? p.getDepartment().getId() : null)
                .departmentCode(p.getDepartment() != null ? p.getDepartment().getDepartmentCode() : null)
                .departmentName(p.getDepartment() != null ? p.getDepartment().getDepartmentName() : null)
                .joiningDate(p.getJoiningDate())
                .employeeType(p.getEmployeeType())
                .address(p.getAddress())
                .district(p.getDistrict())
                .state(p.getState())
                .pinCode(p.getPinCode())
                .emergencyContact(p.getEmergencyContact())
                .employmentStatus(p.getEmploymentStatus())
                .approvalStatus(approvalStatus)
                .createdByName(p.getCreatedBy() != null ? p.getCreatedBy().getFullName() : "System")
                .createdAt(p.getCreatedAt())
                .updatedAt(p.getUpdatedAt())
                .build();
    }
}
