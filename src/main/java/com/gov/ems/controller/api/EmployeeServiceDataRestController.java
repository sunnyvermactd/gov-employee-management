package com.gov.ems.controller.api;

import java.time.LocalDate;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.gov.ems.dto.common.ApiResponse;
import com.gov.ems.dto.employee.EmployeeDocumentResponse;
import com.gov.ems.dto.employee.EmployeeQualificationRequest;
import com.gov.ems.dto.employee.EmployeeQualificationResponse;
import com.gov.ems.dto.employee.EmployeeSalaryRequest;
import com.gov.ems.dto.employee.EmployeeSalaryResponse;
import com.gov.ems.dto.employee.EmployeeServiceHistoryRequest;
import com.gov.ems.dto.employee.EmployeeServiceHistoryResponse;
import com.gov.ems.dto.employee.EmployeeSkillRequest;
import com.gov.ems.dto.employee.EmployeeSkillResponse;
import com.gov.ems.dto.employee.EmployeeTrainingRequest;
import com.gov.ems.dto.employee.EmployeeTrainingResponse;
import com.gov.ems.security.UserPrincipal;
import com.gov.ems.service.EmployeeProfileService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/employees/{employeeId}")
@PreAuthorize("hasAnyRole('DEPARTMENT_ADMIN','OFFICE_ADMIN_CREATER','OFFICE_ADMIN_APPROVER','SUPER_ADMIN')")
@RequiredArgsConstructor
public class EmployeeServiceDataRestController {
	private final EmployeeProfileService service;

	@GetMapping("/service-history")
	public ResponseEntity<ApiResponse<List<EmployeeServiceHistoryResponse>>> serviceHistory(
			@PathVariable Long employeeId, @AuthenticationPrincipal UserPrincipal u) {
		return ResponseEntity
				.ok(ApiResponse.success("Service history retrieved", service.getServiceHistory(employeeId, u)));
	}

	@PostMapping("/service-history")
	@PreAuthorize("hasAnyRole('OFFICE_ADMIN_CREATER','SUPER_ADMIN')")
	public ResponseEntity<ApiResponse<EmployeeServiceHistoryResponse>> addServiceHistory(@PathVariable Long employeeId,
			@Valid @RequestBody EmployeeServiceHistoryRequest r, @AuthenticationPrincipal UserPrincipal u) {
		return ResponseEntity
				.ok(ApiResponse.success("Service history added", service.addServiceHistory(employeeId, r, u)));
	}

	@PutMapping("/service-history/{recordId}")
	@PreAuthorize("hasAnyRole('OFFICE_ADMIN_CREATER','SUPER_ADMIN')")
	public ResponseEntity<ApiResponse<EmployeeServiceHistoryResponse>> updateServiceHistory(
			@PathVariable Long employeeId, @PathVariable Long recordId,
			@Valid @RequestBody EmployeeServiceHistoryRequest r, @AuthenticationPrincipal UserPrincipal u) {
		return ResponseEntity.ok(ApiResponse.success("Service history updated",
				service.updateServiceHistory(employeeId, recordId, r, u)));
	}

	@DeleteMapping("/service-history/{recordId}")
	@PreAuthorize("hasAnyRole('OFFICE_ADMIN_CREATER','SUPER_ADMIN')")
	public ResponseEntity<ApiResponse<Void>> deleteServiceHistory(@PathVariable Long employeeId,
			@PathVariable Long recordId, @AuthenticationPrincipal UserPrincipal u) {
		service.deleteServiceHistory(employeeId, recordId, u);
		return ResponseEntity.ok(ApiResponse.success("Service history deleted", null));
	}

	@GetMapping("/salary-history")
	public ResponseEntity<ApiResponse<List<EmployeeSalaryResponse>>> salary(@PathVariable Long employeeId,
			@AuthenticationPrincipal UserPrincipal u) {
		return ResponseEntity
				.ok(ApiResponse.success("Salary history retrieved", service.getSalaryHistory(employeeId, u)));
	}

	@PostMapping("/salary-history")
	@PreAuthorize("hasAnyRole('OFFICE_ADMIN_CREATER','SUPER_ADMIN')")
	public ResponseEntity<ApiResponse<EmployeeSalaryResponse>> addSalary(@PathVariable Long employeeId,
			@Valid @RequestBody EmployeeSalaryRequest r, @AuthenticationPrincipal UserPrincipal u) {
		return ResponseEntity.ok(ApiResponse.success("Salary history added", service.addSalary(employeeId, r, u)));
	}

	@PutMapping("/salary-history/{recordId}")
	@PreAuthorize("hasAnyRole('OFFICE_ADMIN_CREATER','SUPER_ADMIN')")
	public ResponseEntity<ApiResponse<EmployeeSalaryResponse>> updateSalary(@PathVariable Long employeeId,
			@PathVariable Long recordId, @Valid @RequestBody EmployeeSalaryRequest r,
			@AuthenticationPrincipal UserPrincipal u) {
		return ResponseEntity
				.ok(ApiResponse.success("Salary history updated", service.updateSalary(employeeId, recordId, r, u)));
	}

	@DeleteMapping("/salary-history/{recordId}")
	@PreAuthorize("hasAnyRole('OFFICE_ADMIN_CREATER','SUPER_ADMIN')")
	public ResponseEntity<ApiResponse<Void>> deleteSalary(@PathVariable Long employeeId, @PathVariable Long recordId,
			@AuthenticationPrincipal UserPrincipal u) {
		service.deleteSalary(employeeId, recordId, u);
		return ResponseEntity.ok(ApiResponse.success("Salary history deleted", null));
	}

	@GetMapping("/qualifications")
	public ResponseEntity<ApiResponse<List<EmployeeQualificationResponse>>> qualifications(
			@PathVariable Long employeeId, @AuthenticationPrincipal UserPrincipal u) {
		return ResponseEntity
				.ok(ApiResponse.success("Qualifications retrieved", service.getQualifications(employeeId, u)));
	}

	@PostMapping("/qualifications")
	@PreAuthorize("hasAnyRole('OFFICE_ADMIN_CREATER','SUPER_ADMIN')")
	public ResponseEntity<ApiResponse<EmployeeQualificationResponse>> addQualification(@PathVariable Long employeeId,
			@Valid @RequestBody EmployeeQualificationRequest r, @AuthenticationPrincipal UserPrincipal u) {
		return ResponseEntity
				.ok(ApiResponse.success("Qualification added", service.addQualification(employeeId, r, u)));
	}

	@PutMapping("/qualifications/{recordId}")
	@PreAuthorize("hasAnyRole('OFFICE_ADMIN_CREATER','SUPER_ADMIN')")
	public ResponseEntity<ApiResponse<EmployeeQualificationResponse>> updateQualification(@PathVariable Long employeeId,
			@PathVariable Long recordId, @Valid @RequestBody EmployeeQualificationRequest r,
			@AuthenticationPrincipal UserPrincipal u) {
		return ResponseEntity.ok(
				ApiResponse.success("Qualification updated", service.updateQualification(employeeId, recordId, r, u)));
	}

	@DeleteMapping("/qualifications/{recordId}")
	@PreAuthorize("hasAnyRole('OFFICE_ADMIN_CREATER','SUPER_ADMIN')")
	public ResponseEntity<ApiResponse<Void>> deleteQualification(@PathVariable Long employeeId,
			@PathVariable Long recordId, @AuthenticationPrincipal UserPrincipal u) {
		service.deleteQualification(employeeId, recordId, u);
		return ResponseEntity.ok(ApiResponse.success("Qualification deleted", null));
	}

	@GetMapping("/trainings")
	public ResponseEntity<ApiResponse<List<EmployeeTrainingResponse>>> trainings(@PathVariable Long employeeId,
			@AuthenticationPrincipal UserPrincipal u) {
		return ResponseEntity
				.ok(ApiResponse.success("Training records retrieved", service.getTrainings(employeeId, u)));
	}

	@PostMapping("/trainings")
	@PreAuthorize("hasAnyRole('OFFICE_ADMIN_CREATER','SUPER_ADMIN')")
	public ResponseEntity<ApiResponse<EmployeeTrainingResponse>> addTraining(@PathVariable Long employeeId,
			@Valid @RequestBody EmployeeTrainingRequest r, @AuthenticationPrincipal UserPrincipal u) {
		return ResponseEntity.ok(ApiResponse.success("Training added", service.addTraining(employeeId, r, u)));
	}

	@PutMapping("/trainings/{recordId}")
	@PreAuthorize("hasAnyRole('OFFICE_ADMIN_CREATER','SUPER_ADMIN')")
	public ResponseEntity<ApiResponse<EmployeeTrainingResponse>> updateTraining(@PathVariable Long employeeId,
			@PathVariable Long recordId, @Valid @RequestBody EmployeeTrainingRequest r,
			@AuthenticationPrincipal UserPrincipal u) {
		return ResponseEntity
				.ok(ApiResponse.success("Training updated", service.updateTraining(employeeId, recordId, r, u)));
	}

	@DeleteMapping("/trainings/{recordId}")
	@PreAuthorize("hasAnyRole('OFFICE_ADMIN_CREATER','SUPER_ADMIN')")
	public ResponseEntity<ApiResponse<Void>> deleteTraining(@PathVariable Long employeeId, @PathVariable Long recordId,
			@AuthenticationPrincipal UserPrincipal u) {
		service.deleteTraining(employeeId, recordId, u);
		return ResponseEntity.ok(ApiResponse.success("Training deleted", null));
	}

	@GetMapping("/skills")
	public ResponseEntity<ApiResponse<List<EmployeeSkillResponse>>> skills(@PathVariable Long employeeId,
			@AuthenticationPrincipal UserPrincipal u) {
		return ResponseEntity.ok(ApiResponse.success("Skills retrieved", service.getSkills(employeeId, u)));
	}

	@PostMapping("/skills")
	@PreAuthorize("hasAnyRole('OFFICE_ADMIN_CREATER','SUPER_ADMIN')")
	public ResponseEntity<ApiResponse<EmployeeSkillResponse>> addSkill(@PathVariable Long employeeId,
			@Valid @RequestBody EmployeeSkillRequest r, @AuthenticationPrincipal UserPrincipal u) {
		return ResponseEntity.ok(ApiResponse.success("Skill added", service.addSkill(employeeId, r, u)));
	}

	@PostMapping(value = "/documents", consumes = "multipart/form-data")
	@PreAuthorize("hasAnyRole('OFFICE_ADMIN_CREATER','SUPER_ADMIN')")
	public ResponseEntity<ApiResponse<EmployeeDocumentResponse>> uploadDocument(@PathVariable Long employeeId,
			@RequestPart("file") MultipartFile file, @RequestParam String documentType,
			@RequestParam(required = false) String documentName, @RequestParam(required = false) String documentNumber,
			@RequestParam(required = false) LocalDate documentDate, @AuthenticationPrincipal UserPrincipal u) {
		return ResponseEntity.ok(ApiResponse.success("Document uploaded",
				service.uploadDocument(employeeId, file, documentType, documentName, documentNumber, documentDate, u)));
	}

	@DeleteMapping("/documents/{recordId}")
	@PreAuthorize("hasAnyRole('OFFICE_ADMIN_CREATER','SUPER_ADMIN')")
	public ResponseEntity<ApiResponse<Void>> deleteDocument(@PathVariable Long employeeId, @PathVariable Long recordId,
			@AuthenticationPrincipal UserPrincipal u) {
		service.deleteDocument(employeeId, recordId, u);
		return ResponseEntity.ok(ApiResponse.success("Document deleted", null));
	}

	@GetMapping("/documents")
	public ResponseEntity<ApiResponse<List<EmployeeDocumentResponse>>> documents(@PathVariable Long employeeId,
			@AuthenticationPrincipal UserPrincipal u) {
		return ResponseEntity.ok(ApiResponse.success("Documents retrieved", service.getDocuments(employeeId, u)));
	}
}
