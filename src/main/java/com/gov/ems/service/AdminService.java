package com.gov.ems.service;

import com.gov.ems.common.enums.ApprovalStatus;
import com.gov.ems.common.enums.AuditAction;
import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.dto.admin.*;
import com.gov.ems.entity.AppUser;
import com.gov.ems.entity.Department;
import com.gov.ems.entity.UserApproval;
import com.gov.ems.exception.BusinessValidationException;
import com.gov.ems.exception.ResourceNotFoundException;
import com.gov.ems.repository.AppUserRepository;
import com.gov.ems.repository.DepartmentRepository;
import com.gov.ems.repository.UserApprovalRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class AdminService {

    private final UserApprovalRepository userApprovalRepository;
    private final AppUserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<UserApprovalDto> getAllApprovals() {
        return userApprovalRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(this::mapToApprovalDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<UserApprovalDto> getPendingApprovals() {
        return userApprovalRepository.findByStatus(ApprovalStatus.PENDING)
                .stream()
                .map(this::mapToApprovalDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public UserApprovalDto getApprovalById(Long id) {
        UserApproval approval = userApprovalRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Approval request not found with ID: " + id));
        return mapToApprovalDto(approval);
    }

    @Transactional
    public UserApprovalDto decideUserApproval(Long approvalId, ApprovalDecisionRequest request, String adminEmail) {
        UserApproval approval = userApprovalRepository.findById(approvalId)
                .orElseThrow(() -> new ResourceNotFoundException("Approval request not found with ID: " + approvalId));

        AppUser superAdmin = userRepository.findByEmail(adminEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Super Admin user not found"));

        AppUser userToApprove = approval.getUser();
        Department department = userToApprove.getDepartment();

        if (request.getStatus() == ApprovalStatus.APPROVED) {
            // ENFORCE ONE DEPARTMENT ADMIN RULE (Requirement 15)
            if (department != null && userRepository.existsByDepartmentIdAndRoleRoleCodeAndEnabledTrue(
                    department.getId(), RoleCode.DEPARTMENT_ADMIN)) {
                throw new BusinessValidationException(
                        "Department '" + department.getDepartmentName() + "' already has an active Department Admin. " +
                        "Only one active Department Admin is permitted per department."
                );
            }

            userToApprove.setEnabled(true);
            userToApprove.setAccountLocked(false);
            userRepository.save(userToApprove);

            approval.setStatus(ApprovalStatus.APPROVED);
            approval.setRemarks(request.getRemarks() != null ? request.getRemarks() : "Approved by Super Admin");
            approval.setApprovedBy(superAdmin);
            approval.setApprovedAt(LocalDateTime.now());

            auditService.logAction("ADMIN", userToApprove.getId(), AuditAction.SIGNUP_APPROVED, adminEmail,
                    "PENDING", "APPROVED", "Approved signup for user: " + userToApprove.getEmail());

        } else if (request.getStatus() == ApprovalStatus.REJECTED) {
            userToApprove.setEnabled(false);
            userRepository.save(userToApprove);

            approval.setStatus(ApprovalStatus.REJECTED);
            approval.setRemarks(request.getRemarks() != null ? request.getRemarks() : "Rejected by Super Admin");
            approval.setApprovedBy(superAdmin);
            approval.setApprovedAt(LocalDateTime.now());

            auditService.logAction("ADMIN", userToApprove.getId(), AuditAction.SIGNUP_REJECTED, adminEmail,
                    "PENDING", "REJECTED", "Rejected signup for user: " + userToApprove.getEmail());
        }

        userApprovalRepository.save(approval);
        return mapToApprovalDto(approval);
    }

    @Transactional(readOnly = true)
    public List<DepartmentDto> getAllDepartments() {
        return departmentRepository.findAll()
                .stream()
                .map(this::mapToDepartmentDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public DepartmentDto createDepartment(DepartmentDto dto, String adminEmail) {
        if (departmentRepository.existsByDepartmentCode(dto.getDepartmentCode())) {
            throw new BusinessValidationException("Department code already exists: " + dto.getDepartmentCode());
        }

        Department department = Department.builder()
                .departmentCode(dto.getDepartmentCode().toUpperCase())
                .departmentName(dto.getDepartmentName())
                .description(dto.getDescription())
                .active(dto.isActive())
                .build();

        department = departmentRepository.save(department);
        auditService.logAction("ADMIN", department.getId(), AuditAction.PROFILE_CREATED, adminEmail,
                null, department.getDepartmentName(), "Created new department");

        return mapToDepartmentDto(department);
    }

    private UserApprovalDto mapToApprovalDto(UserApproval approval) {
        AppUser u = approval.getUser();
        return UserApprovalDto.builder()
                .id(approval.getId())
                .userId(u.getId())
                .userFullName(u.getFullName())
                .userEmail(u.getEmail())
                .userMobileNo(u.getMobileNo())
                .departmentId(u.getDepartment() != null ? u.getDepartment().getId() : null)
                .departmentName(u.getDepartment() != null ? u.getDepartment().getDepartmentName() : "N/A")
                .roleCode(u.getRole().getRoleCode().name())
                .status(approval.getStatus())
                .remarks(approval.getRemarks())
                .approvedByName(approval.getApprovedBy() != null ? approval.getApprovedBy().getFullName() : null)
                .approvedAt(approval.getApprovedAt())
                .createdAt(approval.getCreatedAt())
                .build();
    }

    private DepartmentDto mapToDepartmentDto(Department d) {
        return DepartmentDto.builder()
                .id(d.getId())
                .departmentCode(d.getDepartmentCode())
                .departmentName(d.getDepartmentName())
                .description(d.getDescription())
                .active(d.isActive())
                .build();
    }
}
