package com.gov.ems.controller.api;

import com.gov.ems.dto.common.ApiResponse;
import com.gov.ems.entity.EmployeeChangeRequest;
import com.gov.ems.security.UserPrincipal;
import com.gov.ems.service.EmployeeChangeRequestService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/employee-approvals")
@RequiredArgsConstructor
public class EmployeeChangeRequestRestController {
	private final EmployeeChangeRequestService service;

	@GetMapping("/pending")
	public ResponseEntity<ApiResponse<List<Map<String, Object>>>> pending(@AuthenticationPrincipal UserPrincipal user) {
		List<Map<String, Object>> rows = new ArrayList<>();
		for (EmployeeChangeRequest r : service.pending(user)) {
			rows.add(Map.of("id", r.getId(), "employeeId", r.getEmployee().getId(), "employeeCode",
					r.getEmployee().getEmployeeCode(), "action", r.getAction(), "status", r.getStatus(), "officeType",
					r.getOfficeType(), "office", r.getOfficeName(), "OFFICE_ADMIN_CREATER", r.getOFFICE_ADMIN_CREATER().getEmail(),
					"createdAt", String.valueOf(r.getCreatedAt())));
		}
		return ResponseEntity.ok(ApiResponse.success("Pending employee actions retrieved", rows));
	}

	@PostMapping("/{id}/decision")
	public ResponseEntity<ApiResponse<String>> decision(@PathVariable Long id, @RequestParam String decision,
			@RequestParam(required = false) String remarks, @AuthenticationPrincipal UserPrincipal user) {
		return ResponseEntity.ok(ApiResponse.success("Decision saved", service.decide(id, decision, remarks, user)));
	}

	@PostMapping("/create/{employeeId}/decision")
	public ResponseEntity<ApiResponse<String>> createDecision(@PathVariable Long employeeId,
			@RequestParam String decision, @RequestParam(required = false) String remarks,
			@AuthenticationPrincipal UserPrincipal user) {
		return ResponseEntity
				.ok(ApiResponse.success("Decision saved", service.decideCreate(employeeId, decision, remarks, user)));
	}
}
