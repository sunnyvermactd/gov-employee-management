package com.gov.ems.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gov.ems.common.enums.ApprovalStatus;
import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.dto.employee.EmployeeProfileRequest;
import com.gov.ems.entity.AppUser;
import com.gov.ems.entity.EmployeeChangeRequest;
import com.gov.ems.entity.EmployeeProfile;
import com.gov.ems.entity.EmployeeProfileApproval;
import com.gov.ems.exception.BusinessValidationException;
import com.gov.ems.exception.ResourceNotFoundException;
import com.gov.ems.exception.UnauthorizedAccessException;
import com.gov.ems.repository.AppUserRepository;
import com.gov.ems.repository.EmployeeChangeRequestRepository;
import com.gov.ems.repository.EmployeeProfileApprovalRepository;
import com.gov.ems.repository.EmployeeProfileRepository;
import com.gov.ems.security.UserPrincipal;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class EmployeeChangeRequestService {
	private final EmployeeChangeRequestRepository repository;
	private final EmployeeProfileRepository employeeRepository;
	private final EmployeeProfileApprovalRepository approvalRepository;
	private final AppUserRepository userRepository;
	private final EmployeeProfileService employeeService;
	private final ObjectMapper objectMapper;

	@Transactional(readOnly = true)
	public List<EmployeeChangeRequest> pending(UserPrincipal user) {
		if (RoleCode.SUPER_ADMIN.name().equals(user.getRoleCode()))
			return repository.findByStatusOrderByCreatedAtAsc("PENDING");
		if (!RoleCode.OFFICE_ADMIN_APPROVER.name().equals(user.getRoleCode()))
			throw new UnauthorizedAccessException(
					"Only Office Admin Approver or Super Admin can review pending employee actions.");
		return repository.findByStatusAndOfficeTypeIgnoreCaseAndOfficeNameIgnoreCaseOrderByCreatedAtAsc("PENDING",
				user.getOfficeType(), user.getOfficeName());
	}

	@Transactional(readOnly = true)
	public List<EmployeeChangeRequest> allRequests(UserPrincipal user) {
		if (RoleCode.SUPER_ADMIN.name().equals(user.getRoleCode())) {
			return repository.findAllByOrderByCreatedAtDesc();
		}
		if (!RoleCode.OFFICE_ADMIN_APPROVER.name().equals(user.getRoleCode())) {
			throw new UnauthorizedAccessException(
					"Only Office Admin Approver or Super Admin can review employee requests.");
		}
		if (user.getOfficeType() == null || user.getOfficeName() == null) {
			throw new UnauthorizedAccessException(
					"Office Admin Approver is not associated with an Office Type and Office.");
		}
		return repository.findAllByOfficeTypeIgnoreCaseAndOfficeNameIgnoreCaseOrderByCreatedAtDesc(user.getOfficeType(),
				user.getOfficeName());
	}

	@Transactional
	public String decide(Long id, String decision, String remarks, UserPrincipal OFFICE_ADMIN_APPROVER) {
		if (!(RoleCode.OFFICE_ADMIN_APPROVER.name().equals(OFFICE_ADMIN_APPROVER.getRoleCode())
				|| RoleCode.SUPER_ADMIN.name().equals(OFFICE_ADMIN_APPROVER.getRoleCode())))
			throw new UnauthorizedAccessException(
					"Only Office Admin Approver or Super Admin can approve/reject employee actions.");
		EmployeeChangeRequest req = repository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Change request not found"));
		if (!"PENDING".equals(req.getStatus()))
			throw new BusinessValidationException("This request has already been decided.");
		EmployeeProfile profile = req.getEmployee();
		if (RoleCode.OFFICE_ADMIN_APPROVER.name().equals(OFFICE_ADMIN_APPROVER.getRoleCode())) {
			if (!OFFICE_ADMIN_APPROVER.getOfficeType().equalsIgnoreCase(req.getOfficeType())
					|| !OFFICE_ADMIN_APPROVER.getOfficeName().equalsIgnoreCase(req.getOfficeName()))
				throw new UnauthorizedAccessException(
						"Office Admin Approver can only review requests from the designated office.");
			if (req.getOFFICE_ADMIN_CREATER() != null
					&& req.getOFFICE_ADMIN_CREATER().getId().equals(OFFICE_ADMIN_APPROVER.getId()))
				throw new UnauthorizedAccessException("Office Admin Creater cannot approve their own request.");
		}
		AppUser actor = userRepository.findById(OFFICE_ADMIN_APPROVER.getId())
				.orElseThrow(() -> new ResourceNotFoundException("Current user not found"));
		String normalized = decision == null ? "" : decision.trim().toUpperCase();
		if ("APPROVED".equals(normalized)) {
			if ("UPDATE".equals(req.getAction())) {
				try {
					EmployeeProfileRequest payload = objectMapper.readValue(req.getPayloadJson(),
							EmployeeProfileRequest.class);
					employeeService.applyEmployeeProfileUpdate(profile.getId(), payload, OFFICE_ADMIN_APPROVER);
				} catch (Exception ex) {
					throw new BusinessValidationException("Unable to apply approved update: " + ex.getMessage());
				}
			} else if ("DELETE".equals(req.getAction())) {
				employeeService.applyEmployeeDelete(profile.getId(), OFFICE_ADMIN_APPROVER);
			}
			req.setStatus("APPROVED");
		} else if ("REJECTED".equals(normalized)) {
			req.setStatus("REJECTED");
		} else
			throw new BusinessValidationException("Decision must be APPROVED or REJECTED.");
		req.setOFFICE_ADMIN_APPROVER(actor);
		req.setRemarks(remarks);
		req.setDecidedAt(LocalDateTime.now());
		repository.save(req);
		log.info(
				"CHECKER_ACTION user={} role={} action={} entity=EMPLOYEE entityId={} officeType={} office={} previousStatus=PENDING newStatus={} remarks={}",
				OFFICE_ADMIN_APPROVER.getEmail(), OFFICE_ADMIN_APPROVER.getRoleCode(), req.getAction(), profile.getId(),
				req.getOfficeType(), req.getOfficeName(), req.getStatus(), remarks);
		return req.getStatus();
	}

	@Transactional
	public String decideCreate(Long employeeId, String decision, String remarks, UserPrincipal OFFICE_ADMIN_APPROVER) {
		if (!(RoleCode.OFFICE_ADMIN_APPROVER.name().equals(OFFICE_ADMIN_APPROVER.getRoleCode())
				|| RoleCode.SUPER_ADMIN.name().equals(OFFICE_ADMIN_APPROVER.getRoleCode())))
			throw new UnauthorizedAccessException(
					"Only Office Admin Approver or Super Admin can approve/reject employee creation.");
		EmployeeProfile profile = employeeRepository.findById(employeeId)
				.orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));
		EmployeeProfileApproval approval = approvalRepository.findByEmployeeProfileId(employeeId)
				.orElseThrow(() -> new ResourceNotFoundException("Employee approval request not found"));

		if (RoleCode.OFFICE_ADMIN_APPROVER.name().equals(OFFICE_ADMIN_APPROVER.getRoleCode())
				&& (!OFFICE_ADMIN_APPROVER.getOfficeType().equalsIgnoreCase(profile.getOfficeType())
						|| !OFFICE_ADMIN_APPROVER.getOfficeName().equalsIgnoreCase(profile.getOfficeName()))) {
			log.warn(
					"MAKER_CHECKER_AUTHORIZATION user={} role={} officeType={} office={} targetOfficeType={} targetOffice={} result=DENIED reason=OFFICE_SCOPE_MISMATCH",
					OFFICE_ADMIN_APPROVER.getEmail(), OFFICE_ADMIN_APPROVER.getRoleCode(),
					OFFICE_ADMIN_APPROVER.getOfficeType(), OFFICE_ADMIN_APPROVER.getOfficeName(),
					profile.getOfficeType(), profile.getOfficeName());
			throw new UnauthorizedAccessException(
					"Office Admin Approver can only approve employees in the designated office.");
		}
		if (RoleCode.OFFICE_ADMIN_APPROVER.name().equals(OFFICE_ADMIN_APPROVER.getRoleCode())
				&& profile.getCreatedBy() != null
				&& profile.getCreatedBy().getId().equals(OFFICE_ADMIN_APPROVER.getId())) {
			log.warn(
					"MAKER_CHECKER_AUTHORIZATION user={} role={} officeType={} office={} targetOfficeType={} targetOffice={} result=DENIED reason=SELF_APPROVAL",
					OFFICE_ADMIN_APPROVER.getEmail(), OFFICE_ADMIN_APPROVER.getRoleCode(),
					OFFICE_ADMIN_APPROVER.getOfficeType(), OFFICE_ADMIN_APPROVER.getOfficeName(),
					profile.getOfficeType(), profile.getOfficeName());
			throw new UnauthorizedAccessException(
					"Office Admin Creater cannot approve or reject their own employee profile.");
		}
		AppUser actor = userRepository.findById(OFFICE_ADMIN_APPROVER.getId())
				.orElseThrow(() -> new ResourceNotFoundException("Current user not found"));
		String normalizedDecision = decision == null ? "" : decision.trim().toUpperCase();
		ApprovalStatus status = "APPROVED".equals(normalizedDecision) ? ApprovalStatus.APPROVED
				: "REJECTED".equals(normalizedDecision) ? ApprovalStatus.REJECTED : null;
		if (status == null)
			throw new BusinessValidationException("Decision must be APPROVED or REJECTED.");
		approval.setStatus(status);
		approval.setRemarks(remarks);
		if (status == ApprovalStatus.APPROVED) {
			approval.setApprovedBy(actor);
			approval.setApprovedAt(LocalDateTime.now());
			approval.setRejectedBy(null);
			approval.setRejectedAt(null);
			if (profile.getEmail() != null) {
				userRepository.findByEmail(profile.getEmail().trim()).ifPresent(account -> {
					if (account.getRole() != null && account.getRole().getRoleCode() == RoleCode.EMPLOYEE) {
						account.setEnabled(true);
						userRepository.save(account);
					}
				});
			}
		} else {
			approval.setRejectedBy(actor);
			approval.setRejectedAt(LocalDateTime.now());
			approval.setApprovedBy(null);
			approval.setApprovedAt(null);
			if (profile.getEmail() != null) {
				userRepository.findByEmail(profile.getEmail().trim()).ifPresent(account -> {
					if (account.getRole() != null && account.getRole().getRoleCode() == RoleCode.EMPLOYEE) {
						account.setEnabled(false);
						userRepository.save(account);
					}
				});
			}
		}
		approvalRepository.save(approval);
		log.info(
				"CHECKER_ACTION user={} role={} action={} entity=EMPLOYEE entityId={} officeType={} office={} previousStatus=PENDING newStatus={}",
				OFFICE_ADMIN_APPROVER.getEmail(), OFFICE_ADMIN_APPROVER.getRoleCode(), "CREATE", employeeId,
				profile.getOfficeType(), profile.getOfficeName(), status);
		return status.name();
	}
}
