package com.gov.ems.controller.api;

import com.gov.ems.common.enums.ApprovalStatus;
import com.gov.ems.dto.admin.*;
import com.gov.ems.dto.common.ApiResponse;
import com.gov.ems.security.UserPrincipal;
import com.gov.ems.service.AdminService;
import com.gov.ems.service.EmployeeProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminRestController {

    private final AdminService adminService;
    private final EmployeeProfileService profileService;

    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<DashboardStatsDto>> getDashboard(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        DashboardStatsDto stats = profileService.getDashboardStats(userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Dashboard stats retrieved successfully", stats));
    }

    @GetMapping("/approvals")
    public ResponseEntity<ApiResponse<List<UserApprovalDto>>> getApprovals(
            @RequestParam(required = false, defaultValue = "false") boolean pendingOnly) {
        List<UserApprovalDto> approvals = pendingOnly ?
                adminService.getPendingApprovals() : adminService.getAllApprovals();
        return ResponseEntity.ok(ApiResponse.success("User approvals retrieved", approvals));
    }

    @GetMapping("/approvals/{id}")
    public ResponseEntity<ApiResponse<UserApprovalDto>> getApprovalById(@PathVariable Long id) {
        UserApprovalDto approval = adminService.getApprovalById(id);
        return ResponseEntity.ok(ApiResponse.success("Approval details retrieved", approval));
    }

    @PutMapping("/approvals/{id}/approve")
    public ResponseEntity<ApiResponse<UserApprovalDto>> approveUser(
            @PathVariable Long id,
            @RequestBody(required = false) ApprovalDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        if (request == null) {
            request = new ApprovalDecisionRequest(ApprovalStatus.APPROVED, "Approved by Super Admin");
        } else {
            request.setStatus(ApprovalStatus.APPROVED);
        }
        UserApprovalDto result = adminService.decideUserApproval(id, request, userPrincipal.getEmail());
        return ResponseEntity.ok(ApiResponse.success("User approved successfully", result));
    }

    @PutMapping("/approvals/{id}/reject")
    public ResponseEntity<ApiResponse<UserApprovalDto>> rejectUser(
            @PathVariable Long id,
            @RequestBody(required = false) ApprovalDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        if (request == null) {
            request = new ApprovalDecisionRequest(ApprovalStatus.REJECTED, "Rejected by Super Admin");
        } else {
            request.setStatus(ApprovalStatus.REJECTED);
        }
        UserApprovalDto result = adminService.decideUserApproval(id, request, userPrincipal.getEmail());
        return ResponseEntity.ok(ApiResponse.success("User rejected successfully", result));
    }

    @GetMapping("/departments")
    public ResponseEntity<ApiResponse<List<DepartmentDto>>> getDepartments() {
        List<DepartmentDto> departments = adminService.getAllDepartments();
        return ResponseEntity.ok(ApiResponse.success("Departments retrieved", departments));
    }

    @PostMapping("/departments")
    public ResponseEntity<ApiResponse<DepartmentDto>> createDepartment(
            @Valid @RequestBody DepartmentDto dto,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        DepartmentDto created = adminService.createDepartment(dto, userPrincipal.getEmail());
        return ResponseEntity.ok(ApiResponse.success("Department created successfully", created));
    }
}
