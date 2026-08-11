package com.gov.ems.controller.api;

import com.gov.ems.dto.common.ApiResponse;
import com.gov.ems.dto.employee.EmployeeProfileRequest;
import com.gov.ems.dto.employee.EmployeeProfileResponse;
import com.gov.ems.security.UserPrincipal;
import com.gov.ems.service.EmployeeProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/employees")
@PreAuthorize("hasAnyRole('DEPARTMENT_ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class EmployeeProfileRestController {

    private final EmployeeProfileService profileService;

    @PostMapping
    public ResponseEntity<ApiResponse<EmployeeProfileResponse>> createEmployeeProfile(
            @Valid @RequestBody EmployeeProfileRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        EmployeeProfileResponse response = profileService.createEmployeeProfile(request, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Employee profile created successfully", response));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<EmployeeProfileResponse>>> getEmployeeProfiles(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        
        Sort sort = direction.equalsIgnoreCase("asc") ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(page, size, sort);
        Page<EmployeeProfileResponse> profiles = profileService.getEmployeeProfiles(userPrincipal, keyword, pageable);
        return ResponseEntity.ok(ApiResponse.success("Employee profiles retrieved", profiles));
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<Page<EmployeeProfileResponse>>> searchEmployeeProfiles(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("fullName").ascending());
        Page<EmployeeProfileResponse> profiles = profileService.getEmployeeProfiles(userPrincipal, keyword, pageable);
        return ResponseEntity.ok(ApiResponse.success("Search results retrieved", profiles));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<EmployeeProfileResponse>> getEmployeeProfileById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        EmployeeProfileResponse response = profileService.getEmployeeProfileById(id, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Employee profile details retrieved", response));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<EmployeeProfileResponse>> updateEmployeeProfile(
            @PathVariable Long id,
            @Valid @RequestBody EmployeeProfileRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        EmployeeProfileResponse response = profileService.updateEmployeeProfile(id, request, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Employee profile updated successfully", response));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteEmployeeProfile(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        profileService.deleteEmployeeProfile(id, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Employee profile deleted successfully"));
    }
}
