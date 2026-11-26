package com.gov.ems.service;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import javax.imageio.ImageIO;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gov.ems.common.enums.ApprovalStatus;
import com.gov.ems.common.enums.AuditAction;
import com.gov.ems.common.enums.EmployeeType;
import com.gov.ems.common.enums.EmploymentStatus;
import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.dto.admin.DashboardStatsDto;
import com.gov.ems.dto.employee.AddressEmergencyContactRequest;
import com.gov.ems.dto.employee.EmployeeDocumentRequest;
import com.gov.ems.dto.employee.EmployeeDocumentResponse;
import com.gov.ems.dto.employee.EmployeeProfileRequest;
import com.gov.ems.dto.employee.EmployeeProfileResponse;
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
import com.gov.ems.entity.AppUser;
import com.gov.ems.entity.Caste;
import com.gov.ems.entity.Designation;
import com.gov.ems.entity.EmployeeBankDetails;
import com.gov.ems.entity.EmployeeChangeRequest;
import com.gov.ems.entity.EmployeeDocument;
import com.gov.ems.entity.EmployeeProfile;
import com.gov.ems.entity.EmployeeProfileApproval;
import com.gov.ems.entity.EmployeeQualification;
import com.gov.ems.entity.EmployeeSalary;
import com.gov.ems.entity.EmployeeServiceHistory;
import com.gov.ems.entity.EmployeeSkill;
import com.gov.ems.entity.EmployeeTraining;
import com.gov.ems.entity.Location;
import com.gov.ems.entity.Role;
import com.gov.ems.entity.Skill;
import com.gov.ems.exception.BusinessValidationException;
import com.gov.ems.exception.ResourceNotFoundException;
import com.gov.ems.exception.UnauthorizedAccessException;
import com.gov.ems.master.entity.DepartmentDesignation;
import com.gov.ems.master.entity.OfficeMaster;
import com.gov.ems.master.repository.DepartmentDesignationRepository;
import com.gov.ems.master.repository.AccountTypeMasterRepository;
import com.gov.ems.master.repository.OfficeMasterRepository;
import com.gov.ems.repository.AppUserRepository;
import com.gov.ems.repository.CasteRepository;
import com.gov.ems.repository.DesignationRepository;
import com.gov.ems.repository.DistrictRepository;
import com.gov.ems.repository.EmployeeBankDetailsRepository;
import com.gov.ems.repository.EmployeeChangeRequestRepository;
import com.gov.ems.repository.EmployeeDocumentRepository;
import com.gov.ems.repository.EmployeeProfileApprovalRepository;
import com.gov.ems.repository.EmployeeProfileRepository;
import com.gov.ems.repository.EmployeeQualificationRepository;
import com.gov.ems.repository.EmployeeSalaryRepository;
import com.gov.ems.repository.EmployeeServiceHistoryRepository;
import com.gov.ems.repository.EmployeeSkillRepository;
import com.gov.ems.repository.EmployeeTrainingRepository;
import com.gov.ems.repository.LocationRepository;
import com.gov.ems.repository.RoleRepository;
import com.gov.ems.repository.SkillRepository;
import com.gov.ems.repository.StateRepository;
import com.gov.ems.security.UserPrincipal;
import com.gov.ems.validation.DateRangeValidationService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class EmployeeProfileService {

	private final EmployeeProfileRepository employeeProfileRepository;
	private final EmployeeProfileApprovalRepository profileApprovalRepository;
	private final AppUserRepository userRepository;
	private final AuditService auditService;
	private final CasteRepository casteRepository;
	private final DesignationRepository designationRepository;
	private final OfficeMasterRepository officeRepository;
	private final DepartmentDesignationRepository departmentDesignationRepository;
	private final AccountTypeMasterRepository accountTypeMasterRepository;
	private final LocationRepository locationRepository;
	private final EmployeeServiceHistoryRepository serviceHistoryRepository;
	private final EmployeeSalaryRepository salaryRepository;
	private final EmployeeQualificationRepository qualificationRepository;
	private final EmployeeTrainingRepository trainingRepository;
	private final EmployeeSkillRepository employeeSkillRepository;
	private final SkillRepository skillRepository;
	private final EmployeeDocumentRepository documentRepository;
	private final EmployeeBankDetailsRepository bankDetailsRepository;
	private final DateRangeValidationService dateRangeValidationService;
	private final com.gov.ems.validation.EmployeeProfileBusinessValidationService businessValidationService;
	private final StateRepository stateRepository;
	private final DistrictRepository districtRepository;
	private final RoleRepository roleRepository;
	private final PasswordEncoder passwordEncoder;
	private final EmployeeChangeRequestRepository changeRequestRepository;
	private final ObjectMapper objectMapper;

	@org.springframework.beans.factory.annotation.Value("${ems.storage.employee-documents:uploads/employee-documents}")
	private String documentStorageRoot;

	@org.springframework.beans.factory.annotation.Value("${ems.storage.profile-photos:uploads/profile-photos}")
	private String profilePhotoStorageRoot;

	/** Creates the minimum employee record required to start the 14-step wizard. */
	@Transactional
	public EmployeeProfileResponse createEmployeeProfileDraft(EmployeeProfileRequest request,
			UserPrincipal userPrincipal) {

		if (!RoleCode.OFFICE_ADMIN_CREATER.name().equals(userPrincipal.getRoleCode())
				&& !RoleCode.SUPER_ADMIN.name().equals(userPrincipal.getRoleCode())) {
			throw new UnauthorizedAccessException("Only Office Admin Creater or Super Admin can create employee profiles.");
		}

		// SUPER_ADMIN can create the seven high-level departmental employees.
		// These employees are still normal EMPLOYEE profiles.
		DepartmentDesignation departmentDesignation = null;

		if (RoleCode.SUPER_ADMIN.name().equals(userPrincipal.getRoleCode())) {

			if (request.getDepartmentDesignationId() == null) {
				throw new BusinessValidationException(
						"Department Designation is required when Super Admin creates an employee.");
			}

			departmentDesignation = departmentDesignationRepository.findById(request.getDepartmentDesignationId())
					.orElseThrow(() -> new ResourceNotFoundException("Department Designation not found"));

			if (!departmentDesignation.isActive()) {
				throw new BusinessValidationException("Department Designation is inactive.");
			}
			if (!java.util.Set.of("COMMISSIONER_OF_TAXES", "SPECIAL_COMMISSIONER_OF_TAXES",
					"ADDITIONAL_COMMISSIONER_OF_TAXES", "JOINT_COMMISSIONER_OF_TAXES",
					"INFORMATION_TECHNOLOGY_OFFICER", "DEPUTY_COMMISSIONER_OF_TAXES",
					"ASSISTANT_COMMISSIONER_OF_TAXES").contains(departmentDesignation.getCode())) {
				throw new UnauthorizedAccessException("Super Admin can create only the seven designated officer employee profiles.");
			}

		} else if (request.getDepartmentDesignationId() != null) {

			throw new UnauthorizedAccessException(
					"Only Super Admin can create employees with a Department Designation.");
		}

		businessValidationService.validatePersonalInformation(request);

		OfficeMaster scopeOffice = resolveScopeOffice(request, userPrincipal);

		if (StringUtils.hasText(request.getPranNumber())
				&& employeeProfileRepository.existsByPranNumber(request.getPranNumber().trim())) {

			throw new BusinessValidationException("PRAN is already registered.");
		}

		AppUser currentUser = userRepository.findById(userPrincipal.getId())
				.orElseThrow(() -> new ResourceNotFoundException("Current user not found"));

		EmployeeProfile profile = EmployeeProfile.builder()
				.employeeCode(generateEmployeeCode(request.getFullName())).fullName(request.getFullName())
				.dateOfBirth(request.getDateOfBirth()).gender(request.getGender()).maritalStatus(request.getMaritalStatus()).pwbd(Boolean.TRUE.equals(request.getPwbd()))
				.disabilityType(request.getDisabilityType()).disabilityPercentage(request.getDisabilityPercentage())
				.udidNumber(request.getUdidNumber()).mobileNo(request.getMobileNo())
				.email(request.getEmail()).photoStorageKey(request.getPhotoStorageKey())
				.retirementDate(request.getRetirementDate()).officeType(scopeOffice.getOfficeType().getCode())
				.accountType(accountTypeMasterRepository.findByRoleCodeAndActiveTrue(userPrincipal.getRoleCode()).map(x -> x.getCode()).orElse(null))
				.officeName(scopeOffice.getOfficeName())
				.designation(departmentDesignation != null ? departmentDesignation.getName() : request.getDesignation())
				.joiningDate(request.getJoiningDate()).employeeType(EmployeeType.PERMANENT)
				.address(request.getAddress()).district(request.getDistrict()).state(request.getState())
				.pinCode(request.getPinCode()).emergencyContact(request.getEmergencyContact())
				.employmentStatus(EmploymentStatus.ACTIVE).createdBy(currentUser).updatedBy(currentUser).build();

		if (request.getCasteId() != null) {

			Caste caste = casteRepository.findById(request.getCasteId())
					.orElseThrow(() -> new ResourceNotFoundException("Caste not found"));

			if (!caste.isActive()) {
				throw new BusinessValidationException("Caste is inactive.");
			}

			profile.setCaste(caste);
		}

		/*
		 * IMPORTANT: Do not reassign profile.
		 *
		 * The old code:
		 *
		 * profile = employeeProfileRepository.save(profile);
		 *
		 * made profile non-effectively-final and caused the lambda error.
		 *
		 * Instead, save it into a separate final variable.
		 */
		final EmployeeProfile savedProfile = employeeProfileRepository.save(profile);

		/*
		 * Create service history for Super Admin-created Department Designation
		 * employees.
		 *
		 * Use savedProfile inside the lambda because it is final.
		 */
		if (departmentDesignation != null && request.getJoiningDate() != null) {

			final String designationName = departmentDesignation.getName();

			designationRepository.findByNameIgnoreCaseAndActiveTrue(designationName).ifPresent(
					d -> serviceHistoryRepository.save(EmployeeServiceHistory.builder().employee(savedProfile)
							.designation(d).office(scopeOffice).fromDate(request.getJoiningDate()).build()));
		}

		/*
		 * Office Admin Creater: PENDING -> OFFICE_ADMIN_APPROVER must approve.
		 *
		 * Super Admin: APPROVED immediately.
		 */
		ApprovalStatus draftStatus = RoleCode.OFFICE_ADMIN_CREATER.name().equals(userPrincipal.getRoleCode()) ? ApprovalStatus.PENDING
				: ApprovalStatus.APPROVED;

		EmployeeProfileApproval approval = EmployeeProfileApproval.builder().employeeProfile(savedProfile)
				.status(draftStatus).remarks("Profile draft created by " + userPrincipal.getRoleCode())
				.approvedBy(draftStatus == ApprovalStatus.APPROVED ? currentUser : null)
				.approvedAt(draftStatus == ApprovalStatus.APPROVED ? savedProfile.getCreatedAt() : null).build();

		profileApprovalRepository.save(approval);

		auditService.logAction("EMPLOYEE", savedProfile.getId(), AuditAction.PROFILE_CREATED, userPrincipal.getEmail(),
				null, savedProfile.getEmployeeCode(),
				"Employee profile wizard started for: " + savedProfile.getFullName());

		return mapToProfileResponse(savedProfile, draftStatus);
	}

	/**
	 * Saves only Personal Information. Other wizard steps own their respective
	 * data.
	 */
	@Transactional
	public EmployeeProfileResponse updatePersonalInformation(Long id, EmployeeProfileRequest request,
			UserPrincipal userPrincipal) {
		businessValidationService.validatePersonalInformation(request);
		EmployeeProfile profile = employeeProfileRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Employee profile not found with ID: " + id));
		validateOfficeAccess(profile, userPrincipal);
//		if (StringUtils.hasText(request.getEmail())
//				&& employeeProfileRepository.existsByEmail(request.getEmail().trim())
//				&& !request.getEmail().trim().equalsIgnoreCase(profile.getEmail())) {
//			throw new BusinessValidationException("Employee profile with this email already exists.");
//		}
//		if (StringUtils.hasText(request.getMobileNo())
//				&& employeeProfileRepository.existsByMobileNo(request.getMobileNo().trim())
//				&& !request.getMobileNo().trim().equals(profile.getMobileNo())) {
//			throw new BusinessValidationException("Employee profile with this mobile number already exists.");
//		}
		AppUser currentUser = userRepository.findById(userPrincipal.getId())
				.orElseThrow(() -> new ResourceNotFoundException("Current user not found"));
		profile.setFullName(request.getFullName());
		profile.setDateOfBirth(request.getDateOfBirth());
		profile.setGender(request.getGender());
        profile.setMaritalStatus(request.getMaritalStatus());
		profile.setPwbd(Boolean.TRUE.equals(request.getPwbd()));
		profile.setDisabilityType(request.getDisabilityType());
		profile.setDisabilityPercentage(request.getDisabilityPercentage());
		profile.setUdidNumber(request.getUdidNumber());
		profile.setMobileNo(request.getMobileNo());
		profile.setEmail(request.getEmail());
		profile.setCaste(null);
		if (request.getCasteId() != null) {
			Caste caste = casteRepository.findById(request.getCasteId())
					.orElseThrow(() -> new ResourceNotFoundException("Caste not found"));
			if (!caste.isActive())
				throw new BusinessValidationException("Caste is inactive.");
			profile.setCaste(caste);
		}
		profile.setJoiningDate(request.getJoiningDate());
		profile.setRetirementDate(request.getRetirementDate());
		profile.setUpdatedBy(currentUser);
		profile = employeeProfileRepository.save(profile);
		auditService.logAction("EMPLOYEE", profile.getId(), AuditAction.PROFILE_UPDATED, userPrincipal.getEmail(), null,
				profile.getEmployeeCode(), "Personal information updated for: " + profile.getFullName());
		return mapToProfileResponse(profile, ApprovalStatus.APPROVED);
	}

	@Transactional
	public EmployeeProfileResponse createEmployeeProfile(EmployeeProfileRequest request, UserPrincipal userPrincipal) {
		if (!RoleCode.OFFICE_ADMIN_CREATER.name().equals(userPrincipal.getRoleCode())
				&& !RoleCode.SUPER_ADMIN.name().equals(userPrincipal.getRoleCode()))
			throw new UnauthorizedAccessException("Only Office Admin Creater or Super Admin can create employee profiles.");

		DepartmentDesignation departmentDesignation = null;
		if (RoleCode.SUPER_ADMIN.name().equals(userPrincipal.getRoleCode())) {
			if (request.getDepartmentDesignationId() == null)
				throw new BusinessValidationException(
						"Department Designation is required when Super Admin creates an employee.");
			departmentDesignation = departmentDesignationRepository.findById(request.getDepartmentDesignationId())
					.orElseThrow(() -> new ResourceNotFoundException("Department Designation not found"));
			if (!departmentDesignation.isActive())
				throw new BusinessValidationException("Department Designation is inactive.");
		} else if (request.getDepartmentDesignationId() != null) {
			throw new UnauthorizedAccessException(
					"Only Super Admin can create employees with a Department Designation.");
		}

		businessValidationService.validateAndNormalize(request);
		// Authorization scope is office type + office.
		OfficeMaster scopeOffice = resolveScopeOffice(request, userPrincipal);

//		if (StringUtils.hasText(request.getEmail()) && employeeProfileRepository.existsByEmail(request.getEmail())) {
//			throw new BusinessValidationException("Employee profile with this email already exists.");
//		}
//		if (StringUtils.hasText(request.getMobileNo())
//				&& employeeProfileRepository.existsByMobileNo(request.getMobileNo())) {
//			throw new BusinessValidationException("Employee profile with this mobile number already exists.");
//		}
		if (StringUtils.hasText(request.getPanNumber())
				&& employeeProfileRepository.existsByPanNumber(request.getPanNumber()))
			throw new BusinessValidationException("PAN is already registered.");
		if (StringUtils.hasText(request.getPranNumber())
				&& employeeProfileRepository.existsByPranNumber(request.getPranNumber()))
			throw new BusinessValidationException("PRAN is already registered.");

		AppUser currentUser = userRepository.findById(userPrincipal.getId())
				.orElseThrow(() -> new ResourceNotFoundException("Current user not found"));

		String employeeCode = generateEmployeeCode(request.getFullName());

		EmployeeProfile profile = EmployeeProfile.builder().employeeCode(employeeCode).fullName(request.getFullName())
				.dateOfBirth(request.getDateOfBirth()).gender(request.getGender()).maritalStatus(request.getMaritalStatus()).pwbd(Boolean.TRUE.equals(request.getPwbd()))
				.disabilityType(request.getDisabilityType()).disabilityPercentage(request.getDisabilityPercentage())
				.udidNumber(request.getUdidNumber()).mobileNo(request.getMobileNo())
				.email(request.getEmail())
				.designation(departmentDesignation != null ? departmentDesignation.getName() : request.getDesignation())
				.fatherName(request.getFatherName()).motherName(request.getMotherName())
				.spouseName(request.getSpouseName()).alternateMobileNo(request.getAlternateMobileNo())
				.personalEmail(request.getPersonalEmail()).officialEmail(request.getOfficialEmail())
				.panNumber(request.getPanNumber()).gpfNumber(request.getGpfNumber())
				.pranNumber(request.getPranNumber()).photoStorageKey(request.getPhotoStorageKey())
				.retirementDate(request.getRetirementDate()).officeType(scopeOffice.getOfficeType().getCode())
				.accountType(accountTypeMasterRepository.findByRoleCodeAndActiveTrue(userPrincipal.getRoleCode()).map(x -> x.getCode()).orElse(null))
				.officeName(scopeOffice.getOfficeName()).joiningDate(request.getJoiningDate())
				.employeeType(EmployeeType.PERMANENT).address(request.getAddress()).district(request.getDistrict())
				.state(request.getState()).pinCode(request.getPinCode()).emergencyContact(request.getEmergencyContact())
				.employmentStatus(
						request.getEmploymentStatus() != null ? request.getEmploymentStatus() : EmploymentStatus.ACTIVE)
				.createdBy(currentUser).updatedBy(currentUser).build();

		if (request.getCasteId() != null) {
			Caste caste = casteRepository.findById(request.getCasteId())
					.orElseThrow(() -> new ResourceNotFoundException("Caste not found"));
			if (!caste.isActive())
				throw new BusinessValidationException("Caste is inactive.");
			profile.setCaste(caste);
		}
		profile = employeeProfileRepository.save(profile);

		// Persist repeatable history/document sections submitted with the same form.
		// If no service-history rows were submitted, retain the existing behavior of
		// creating the initial posting record from the master employment fields.
		if (hasServiceHistoryRows(request)) {
			saveInitialServiceHistoryRows(profile, request.getServiceHistory(), userPrincipal);
		} else if (request.getDesignationId() != null) {
			Designation designation = designationRepository.findById(request.getDesignationId())
					.orElseThrow(() -> new ResourceNotFoundException("Designation not found"));
			if (!designation.isActive())
				throw new BusinessValidationException("Designation is inactive.");

			EmployeeServiceHistory.EmployeeServiceHistoryBuilder historyBuilder = EmployeeServiceHistory.builder()
					.employee(profile).designation(designation).office(scopeOffice)
					.fromDate(request.getJoiningDate() != null ? request.getJoiningDate() : java.time.LocalDate.now());

			if (request.getLocationId() != null) {
				Location location = locationRepository.findById(request.getLocationId())
						.orElseThrow(() -> new ResourceNotFoundException("Location not found"));
				if (!location.isActive())
					throw new BusinessValidationException("Location is inactive.");
				historyBuilder.location(location);
			}

			serviceHistoryRepository.save(historyBuilder.build());
			profile.setDesignation(designation.getName());
			employeeProfileRepository.save(profile);
		}

		saveInitialSalaryRows(profile, request.getSalaryHistory());
		saveInitialQualificationRows(profile, request.getQualifications());
		saveInitialTrainingRows(profile, request.getTrainingSkills());
		saveInitialDocumentRows(profile, request.getDocuments(), userPrincipal);

		// Create Profile Approval record
		ApprovalStatus createStatus = RoleCode.OFFICE_ADMIN_CREATER.name().equals(userPrincipal.getRoleCode()) ? ApprovalStatus.PENDING
				: ApprovalStatus.APPROVED;
		EmployeeProfileApproval approval = EmployeeProfileApproval.builder().employeeProfile(profile)
				.status(createStatus)
				.remarks("Profile created by " + userPrincipal.getRoleCode()
						+ (createStatus == ApprovalStatus.PENDING ? "; awaiting Office Admin Approver approval" : ""))
				.approvedBy(createStatus == ApprovalStatus.APPROVED ? currentUser : null)
				.approvedAt(createStatus == ApprovalStatus.APPROVED ? profile.getCreatedAt() : null).build();

		profileApprovalRepository.save(approval);

		auditService.logAction("EMPLOYEE", profile.getId(), AuditAction.PROFILE_CREATED, userPrincipal.getEmail(), null,
				profile.getEmployeeCode(), "Employee profile created for: " + profile.getFullName());

		return mapToProfileResponse(profile, approval.getStatus());
	}

	private boolean hasServiceHistoryRows(EmployeeProfileRequest request) {
		return request.getServiceHistory() != null && request.getServiceHistory().stream()
				.anyMatch(r -> r != null && (r.getDesignationId() != null || r.getFromDate() != null
						|| StringUtils.hasText(r.getOrderNumber()) || r.getOfficeId() != null
						|| r.getLocationId() != null));
	}

	private void saveInitialServiceHistoryRows(EmployeeProfile profile, List<EmployeeServiceHistoryRequest> rows,
			UserPrincipal user) {
		if (rows == null)
			return;

		for (EmployeeServiceHistoryRequest r : rows) {
			if (r == null)
				continue;
			boolean blank = r.getDesignationId() == null && r.getFromDate() == null && r.getOfficeId() == null
					&& r.getLocationId() == null && !StringUtils.hasText(r.getOrderNumber())
					&& !StringUtils.hasText(r.getRemarks());
			if (blank)
				continue;

			if (r.getDesignationId() == null || r.getFromDate() == null)
				throw new BusinessValidationException("Service History designation and start date are required.");

			validateServiceOverlap(profile.getId(), r.getFromDate(), r.getToDate(), null);

			Designation designation = designationRepository.findById(r.getDesignationId())
					.orElseThrow(() -> new ResourceNotFoundException("Designation not found"));
			if (!designation.isActive())
				throw new BusinessValidationException("Designation is inactive.");

			EmployeeServiceHistory.EmployeeServiceHistoryBuilder b = EmployeeServiceHistory.builder().employee(profile)
					.designation(designation).fromDate(r.getFromDate()).toDate(r.getToDate())
					.orderNumber(r.getOrderNumber()).orderDate(r.getOrderDate()).remarks(r.getRemarks());

			OfficeMaster office = r.getOfficeId() != null
					? officeRepository.findById(r.getOfficeId())
							.orElseThrow(() -> new ResourceNotFoundException("Office not found"))
					: officeRepository
							.findByOfficeType_CodeAndOfficeNameAndActiveTrue(profile.getOfficeType(),
									profile.getOfficeName())
							.orElseThrow(() -> new ResourceNotFoundException(
									"Employee office was not found in the office master."));
			if (!office.isActive())
				throw new BusinessValidationException("Office is inactive.");
			validateOfficeRecordScope(office, user);
			b.office(office);
			if (r.getLocationId() != null) {
				Location location = locationRepository.findById(r.getLocationId())
						.orElseThrow(() -> new ResourceNotFoundException("Location not found"));
				if (!location.isActive())
					throw new BusinessValidationException("Location is inactive.");
				b.location(location);
			}

			serviceHistoryRepository.save(b.build());
		}
	}

	private void saveInitialSalaryRows(EmployeeProfile profile, List<EmployeeSalaryRequest> rows) {
		if (rows == null)
			return;
		for (EmployeeSalaryRequest r : rows) {
			if (r == null)
				continue;
			boolean blank = r.getBasicPay() == null && r.getEffectiveFrom() == null
					&& !StringUtils.hasText(r.getPayScale()) && !StringUtils.hasText(r.getPayLevel())
					&& r.getGradePay() == null && !StringUtils.hasText(r.getRemarks());
			if (blank)
				continue;

			if (r.getBasicPay() == null || r.getEffectiveFrom() == null)
				throw new BusinessValidationException("Salary History basic pay and effective-from date are required.");

			validateSalaryOverlap(profile.getId(), r.getEffectiveFrom(), r.getEffectiveTo(), null);

			salaryRepository.save(EmployeeSalary.builder().employee(profile).basicPay(r.getBasicPay())
					.gradePay(r.getGradePay()).effectiveFrom(r.getEffectiveFrom()).effectiveTo(r.getEffectiveTo())
					.payScale(r.getPayScale()).payLevel(r.getPayLevel()).remarks(r.getRemarks()).build());
		}
	}

	private void saveInitialQualificationRows(EmployeeProfile profile, List<EmployeeQualificationRequest> rows) {
		if (rows == null)
			return;
		for (EmployeeQualificationRequest r : rows) {
			if (r == null)
				continue;
			boolean blank = !StringUtils.hasText(r.getQualificationName()) && r.getStartDate() == null
					&& r.getEndDate() == null && r.getPassingYear() == null;
			if (blank)
				continue;

			if (!StringUtils.hasText(r.getQualificationName()))
				throw new BusinessValidationException("Qualification name is required.");

			if (r.getStartDate() != null || r.getEndDate() != null)
				validateQualificationOverlap(profile.getId(), r.getStartDate(), r.getEndDate(), null);

			qualificationRepository.save(EmployeeQualification.builder().employee(profile)
					.qualificationName(r.getQualificationName()).qualificationType(r.getQualificationType())
					.specialization(r.getSpecialization()).boardUniversity(r.getBoardUniversity())
					.passingYear(r.getPassingYear()).startDate(r.getStartDate()).endDate(r.getEndDate())
					.percentage(r.getPercentage()).grade(r.getGrade()).rollNumber(r.getRollNumber()).build());
		}
	}

	private void saveInitialTrainingRows(EmployeeProfile profile, List<EmployeeTrainingRequest> rows) {
		if (rows == null)
			return;
		for (EmployeeTrainingRequest r : rows) {
			if (r == null)
				continue;
			boolean blank = !StringUtils.hasText(r.getTrainingName()) && r.getFromDate() == null
					&& r.getToDate() == null && !StringUtils.hasText(r.getCertificateNumber());
			if (blank)
				continue;

			if (!StringUtils.hasText(r.getTrainingName()))
				throw new BusinessValidationException("Training name is required.");

			if (r.getFromDate() != null || r.getToDate() != null)
				validateTrainingOverlap(profile.getId(), r.getFromDate(), r.getToDate(), null);

			trainingRepository.save(EmployeeTraining.builder().employee(profile).trainingName(r.getTrainingName())
					.trainingType(r.getTrainingType()).trainingInstitute(r.getTrainingInstitute())
					.fromDate(r.getFromDate()).toDate(r.getToDate()).certificateNumber(r.getCertificateNumber())
					.remarks(r.getRemarks()).build());
		}
	}

	private void saveInitialDocumentRows(EmployeeProfile profile, List<EmployeeDocumentRequest> rows,
			UserPrincipal user) {
		if (rows == null)
			return;
		for (EmployeeDocumentRequest r : rows) {
			if (r == null || r.getFile() == null || r.getFile().isEmpty())
				continue;
			uploadDocument(profile.getId(), r.getFile(), r.getDocumentType(), r.getDocumentName(),
					r.getDocumentNumber(), r.getDocumentDate(), user);
		}
	}

	@Transactional(readOnly = true)
	public Page<EmployeeProfileResponse> getEmployeeProfiles(UserPrincipal userPrincipal, String keyword,
			Pageable pageable) {
		Page<EmployeeProfile> profiles;

		if (RoleCode.SUPER_ADMIN.name().equals(userPrincipal.getRoleCode())
				|| RoleCode.DEPARTMENT_ADMIN.name().equals(userPrincipal.getRoleCode())) {
			if (StringUtils.hasText(keyword)) {
				profiles = employeeProfileRepository.searchAllByKeyword(keyword, pageable);
			} else {
				profiles = employeeProfileRepository.findAll(pageable);
			}
		} else {
			validateOfficeScope(userPrincipal);
			if (StringUtils.hasText(keyword)) {
				profiles = employeeProfileRepository.searchByOfficeScopeAndKeyword(userPrincipal.getOfficeType(),
						userPrincipal.getOfficeName(), keyword, pageable);
			} else {
				profiles = employeeProfileRepository.findByOfficeScope(userPrincipal.getOfficeType(),
						userPrincipal.getOfficeName(), pageable);
			}
		}

		return profiles.map(p -> mapToProfileResponse(p, resolveDisplayApprovalStatus(p.getId())));
	}

	@Transactional
	public String createOrResetEmployeeLogin(Long employeeId, UserPrincipal admin) {
		if (admin == null || !(RoleCode.SUPER_ADMIN.name().equals(admin.getRoleCode())
				|| RoleCode.OFFICE_ADMIN_CREATER.name().equals(admin.getRoleCode())))
			throw new UnauthorizedAccessException("Only administrators can create employee login credentials.");
		EmployeeProfile profile = employeeProfileRepository.findById(employeeId)
				.orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));
		validateOfficeAccess(profile, admin);
		if (!StringUtils.hasText(profile.getEmail()) || !StringUtils.hasText(profile.getMobileNo()))
			throw new BusinessValidationException(
					"Employee email and mobile number are required before creating login credentials.");
		Role employeeRole = roleRepository.findByRoleCode(RoleCode.EMPLOYEE)
				.orElseThrow(() -> new ResourceNotFoundException("EMPLOYEE role not found"));
		AppUser account = userRepository.findByEmail(profile.getEmail().trim()).orElse(null);
		if (account != null && account.getRole().getRoleCode() != RoleCode.EMPLOYEE)
			throw new BusinessValidationException("This email is already used by another system user.");
		if (account == null) {
			if (userRepository.existsByMobileNo(profile.getMobileNo().trim()))
				throw new BusinessValidationException("This mobile number is already used by another user.");
			account = AppUser.builder().fullName(profile.getFullName()).email(profile.getEmail().trim())
					.mobileNo(profile.getMobileNo().trim()).employeeCode(profile.getEmployeeCode())
					.officeType(profile.getOfficeType()).officeName(profile.getOfficeName()).role(employeeRole)
					.enabled(false).accountLocked(false).build();
		}
		String temporaryPassword = java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 10) + "@1";
		account.setFullName(profile.getFullName());
		account.setMobileNo(profile.getMobileNo().trim());
		account.setEmployeeCode(profile.getEmployeeCode());
		account.setOfficeType(profile.getOfficeType());
		account.setOfficeName(profile.getOfficeName());
		account.setRole(employeeRole);
		account.setPassword(passwordEncoder.encode(temporaryPassword));
		ApprovalStatus approvalStatus = profileApprovalRepository.findByEmployeeProfileId(profile.getId())
				.map(EmployeeProfileApproval::getStatus).orElse(ApprovalStatus.PENDING);
		account.setEnabled(approvalStatus == ApprovalStatus.APPROVED);
		account.setAccountLocked(false);
		account.setFailedLoginAttempts(0);
		userRepository.save(account);
		return temporaryPassword;
	}

	@Transactional(readOnly = true)
	public java.util.Optional<Long> findProfileIdByEmployeeCode(String employeeCode) {
		if (!StringUtils.hasText(employeeCode))
			return java.util.Optional.empty();
		return employeeProfileRepository.findByEmployeeCode(employeeCode.trim()).map(EmployeeProfile::getId);
	}

	@Transactional(readOnly = true)
	public EmployeeProfileResponse getEmployeeProfileById(Long id, UserPrincipal userPrincipal) {
		EmployeeProfile profile = employeeProfileRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Employee profile not found with ID: " + id));

		// ENFORCE OFFICE SCOPE CHECK
		validateOfficeAccess(profile, userPrincipal);

		ApprovalStatus status = profileApprovalRepository.findByEmployeeProfileId(profile.getId())
				.map(EmployeeProfileApproval::getStatus).orElse(ApprovalStatus.APPROVED);

		return mapToProfileResponse(profile, status);
	}

	@Transactional
	public EmployeeProfileResponse updateEmployeeProfile(Long id, EmployeeProfileRequest request,
			UserPrincipal userPrincipal) {
		if (userPrincipal == null)
			throw new UnauthorizedAccessException("Authentication is required.");
		if (RoleCode.OFFICE_ADMIN_APPROVER.name().equals(userPrincipal.getRoleCode()))
			throw new UnauthorizedAccessException(
					"Office Admin Approver cannot modify employee profiles. Review and approve/reject OFFICE_ADMIN_CREATER requests.");
		if (RoleCode.OFFICE_ADMIN_CREATER.name().equals(userPrincipal.getRoleCode())) {
			EmployeeProfile profile = employeeProfileRepository.findById(id)
					.orElseThrow(() -> new ResourceNotFoundException("Employee profile not found with ID: " + id));
			validateOfficeAccess(profile, userPrincipal);
			try {
				String payload = objectMapper.writeValueAsString(request);
				AppUser OFFICE_ADMIN_CREATER = userRepository.findById(userPrincipal.getId())
						.orElseThrow(() -> new ResourceNotFoundException("Current user not found"));
				changeRequestRepository.save(EmployeeChangeRequest.builder().employee(profile).action("UPDATE")
						.status("PENDING").officeType(profile.getOfficeType()).officeName(profile.getOfficeName())
						.OFFICE_ADMIN_CREATER(OFFICE_ADMIN_CREATER).payloadJson(payload).remarks("Office Admin Creater update awaiting Office Admin Approver approval").build());
				auditService.logAction("EMPLOYEE", id, AuditAction.PROFILE_UPDATED, userPrincipal.getEmail(), "CURRENT",
						"PENDING", "Office Admin Creater submitted employee update for Office Admin Approver approval");
				return mapToProfileResponse(profile, ApprovalStatus.PENDING);
			} catch (Exception ex) {
				throw new BusinessValidationException("Unable to create pending update request: " + ex.getMessage());
			}
		}
		return applyEmployeeProfileUpdate(id, request, userPrincipal);
	}

	@Transactional
	public EmployeeProfileResponse applyEmployeeProfileUpdate(Long id, EmployeeProfileRequest request,
			UserPrincipal userPrincipal) {
		if (!RoleCode.OFFICE_ADMIN_CREATER.name().equals(userPrincipal.getRoleCode())
				&& !RoleCode.OFFICE_ADMIN_APPROVER.name().equals(userPrincipal.getRoleCode())
				&& !RoleCode.SUPER_ADMIN.name().equals(userPrincipal.getRoleCode()))
			throw new UnauthorizedAccessException(
					"Only Office Admin Creater, Office Admin Approver approval processing, or Super Admin can process employee profile changes.");
		businessValidationService.validateAndNormalize(request);
		EmployeeProfile profile = employeeProfileRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Employee profile not found with ID: " + id));

		// ENFORCE OFFICE SCOPE CHECK
		validateOfficeAccess(profile, userPrincipal);

		AppUser currentUser = userRepository.findById(userPrincipal.getId())
				.orElseThrow(() -> new ResourceNotFoundException("Current user not found"));

//		if (StringUtils.hasText(request.getEmail()) && employeeProfileRepository.existsByEmail(request.getEmail())
//				&& !request.getEmail().equalsIgnoreCase(profile.getEmail())) {
//			throw new BusinessValidationException("Employee profile with this email already exists.");
//		}
//		if (StringUtils.hasText(request.getMobileNo())
//				&& employeeProfileRepository.existsByMobileNo(request.getMobileNo())
//				&& !request.getMobileNo().equals(profile.getMobileNo())) {
//			throw new BusinessValidationException("Employee profile with this mobile number already exists.");
//		}
		if (StringUtils.hasText(request.getPanNumber())
				&& employeeProfileRepository.existsByPanNumber(request.getPanNumber())
				&& !request.getPanNumber().equals(profile.getPanNumber())) {
			throw new BusinessValidationException("PAN is already registered.");
		}

		profile.setFullName(request.getFullName());
		profile.setDateOfBirth(request.getDateOfBirth());
		profile.setGender(request.getGender());
        profile.setMaritalStatus(request.getMaritalStatus());
		profile.setMobileNo(request.getMobileNo());
		profile.setEmail(request.getEmail());
		if (StringUtils.hasText(request.getDesignation())) {
			profile.setDesignation(request.getDesignation());
		}
		profile.setFatherName(request.getFatherName());
		profile.setMotherName(request.getMotherName());
		profile.setSpouseName(request.getSpouseName());
		profile.setAlternateMobileNo(request.getAlternateMobileNo());
		profile.setPersonalEmail(request.getPersonalEmail());
		profile.setOfficialEmail(request.getOfficialEmail());
		if (StringUtils.hasText(request.getPanNumber()))
			profile.setPanNumber(request.getPanNumber());
		// GPF No. must be preserved exactly as entered (free text).
		profile.setGpfNumber(request.getGpfNumber());
		if (StringUtils.hasText(request.getPranNumber()))
			profile.setPranNumber(request.getPranNumber());
		if (StringUtils.hasText(request.getPhotoStorageKey()))
			profile.setPhotoStorageKey(request.getPhotoStorageKey());
		profile.setRetirementDate(request.getRetirementDate());
		if (request.getCasteId() != null) {
			Caste caste = casteRepository.findById(request.getCasteId())
					.orElseThrow(() -> new ResourceNotFoundException("Caste not found"));
			if (!caste.isActive())
				throw new BusinessValidationException("Caste is inactive.");
			profile.setCaste(caste);
		}
		if (request.getDesignationId() != null) {
			Designation designation = designationRepository.findById(request.getDesignationId())
					.orElseThrow(() -> new ResourceNotFoundException("Designation not found"));
			if (!designation.isActive())
				throw new BusinessValidationException("Designation is inactive.");
			java.time.LocalDate effective = request.getJoiningDate() != null ? request.getJoiningDate()
					: java.time.LocalDate.now();
			java.util.Optional<EmployeeServiceHistory> current = serviceHistoryRepository
					.findByEmployeeIdAndToDateIsNull(profile.getId());
			if (current.isEmpty() || !current.get().getDesignation().getId().equals(designation.getId())) {
				current.ifPresent(x -> {
					if (!effective.isBefore(x.getFromDate())) {
						x.setToDate(effective.minusDays(1));
						serviceHistoryRepository.save(x);
					}
				});
				EmployeeServiceHistory.EmployeeServiceHistoryBuilder nextBuilder = EmployeeServiceHistory.builder()
						.employee(profile).designation(designation).fromDate(effective);
				if (request.getOfficeId() != null) {
					OfficeMaster office = officeRepository.findById(request.getOfficeId())
							.orElseThrow(() -> new ResourceNotFoundException("Office not found"));
					if (!office.isActive())
						throw new BusinessValidationException("Office is inactive.");
					nextBuilder.office(office);
				}
				if (request.getLocationId() != null) {
					Location location = locationRepository.findById(request.getLocationId())
							.orElseThrow(() -> new ResourceNotFoundException("Location not found"));
					if (!location.isActive())
						throw new BusinessValidationException("Location is inactive.");
					nextBuilder.location(location);
				}
				serviceHistoryRepository.save(nextBuilder.build());
				profile.setDesignation(designation.getName());
			} else {
				EmployeeServiceHistory currentHistory = current.get();
				if (request.getOfficeId() != null) {
					OfficeMaster office = officeRepository.findById(request.getOfficeId())
							.orElseThrow(() -> new ResourceNotFoundException("Office not found"));
					if (!office.isActive())
						throw new BusinessValidationException("Office is inactive.");
					currentHistory.setOffice(office);
				} else
					currentHistory.setOffice(null);
				if (request.getLocationId() != null) {
					Location location = locationRepository.findById(request.getLocationId())
							.orElseThrow(() -> new ResourceNotFoundException("Location not found"));
					if (!location.isActive())
						throw new BusinessValidationException("Location is inactive.");
					currentHistory.setLocation(location);
				} else
					currentHistory.setLocation(null);
				serviceHistoryRepository.save(currentHistory);
			}
		}
		profile.setJoiningDate(request.getJoiningDate());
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

		auditService.logAction("EMPLOYEE", profile.getId(), AuditAction.PROFILE_UPDATED, userPrincipal.getEmail(), null,
				profile.getEmployeeCode(), "Employee profile updated for: " + profile.getFullName());

		ApprovalStatus status = profileApprovalRepository.findByEmployeeProfileId(profile.getId())
				.map(EmployeeProfileApproval::getStatus).orElse(ApprovalStatus.APPROVED);

		return mapToProfileResponse(profile, status);
	}

	@Transactional
	public void deleteEmployeeProfile(Long id, UserPrincipal userPrincipal) {
		EmployeeProfile profile = employeeProfileRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Employee profile not found with ID: " + id));
		validateOfficeAccess(profile, userPrincipal);
		if (RoleCode.OFFICE_ADMIN_APPROVER.name().equals(userPrincipal.getRoleCode()))
			throw new UnauthorizedAccessException(
					"Office Admin Approver cannot delete employee profiles. Review OFFICE_ADMIN_CREATER requests instead.");
		if (RoleCode.OFFICE_ADMIN_CREATER.name().equals(userPrincipal.getRoleCode())) {
			AppUser OFFICE_ADMIN_CREATER = userRepository.findById(userPrincipal.getId())
					.orElseThrow(() -> new ResourceNotFoundException("Current user not found"));
			changeRequestRepository.save(EmployeeChangeRequest.builder().employee(profile).action("DELETE")
					.status("PENDING").officeType(profile.getOfficeType()).officeName(profile.getOfficeName())
					.OFFICE_ADMIN_CREATER(OFFICE_ADMIN_CREATER).remarks("Office Admin Creater delete awaiting Office Admin Approver approval").build());
			auditService.logAction("EMPLOYEE", id, AuditAction.PROFILE_REJECTED, userPrincipal.getEmail(), "ACTIVE",
					"PENDING", "Office Admin Creater submitted employee delete request");
			return;
		}
		applyEmployeeDelete(id, userPrincipal);
	}

	@Transactional
	public void applyEmployeeDelete(Long id, UserPrincipal userPrincipal) {
		if (!RoleCode.OFFICE_ADMIN_APPROVER.name().equals(userPrincipal.getRoleCode())
				&& !RoleCode.OFFICE_ADMIN_CREATER.name().equals(userPrincipal.getRoleCode())
				&& !RoleCode.SUPER_ADMIN.name().equals(userPrincipal.getRoleCode()))
			throw new UnauthorizedAccessException(
					"Only Office Admin Creater, Office Admin Approver approval processing, or Super Admin can process employee deletion.");
		EmployeeProfile profile = employeeProfileRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Employee profile not found with ID: " + id));
		validateOfficeAccess(profile, userPrincipal);
		profileApprovalRepository.findByEmployeeProfileId(profile.getId()).ifPresent(profileApprovalRepository::delete);
		employeeProfileRepository.delete(profile);
		auditService.logAction("EMPLOYEE", id, AuditAction.PROFILE_REJECTED, userPrincipal.getEmail(),
				profile.getEmployeeCode(), null, "Employee profile deleted after approval");
	}

	@Transactional(readOnly = true)
	public DashboardStatsDto getDashboardStats(UserPrincipal userPrincipal) {
		if (userPrincipal == null) throw new UnauthorizedAccessException("Authentication is required.");

		boolean unrestricted = RoleCode.SUPER_ADMIN.name().equals(userPrincipal.getRoleCode());
		boolean departmentAdmin = RoleCode.DEPARTMENT_ADMIN.name().equals(userPrincipal.getRoleCode());
		String scopeType = null, scopeOffice = null;
		if (departmentAdmin && StringUtils.hasText(userPrincipal.getOfficeType()) && StringUtils.hasText(userPrincipal.getOfficeName())) {
			scopeType = userPrincipal.getOfficeType();
			scopeOffice = userPrincipal.getOfficeName();
		} else if (!unrestricted && !departmentAdmin) {
			validateOfficeScope(userPrincipal);
			scopeType = userPrincipal.getOfficeType();
			scopeOffice = userPrincipal.getOfficeName();
		}

		long total;
		long active;
		long pending;
		List<EmployeeProfile> recentList;
		if (scopeType != null) {
			total = employeeProfileRepository.countByOfficeTypeIgnoreCaseAndOfficeNameIgnoreCase(scopeType, scopeOffice);
			active = employeeProfileRepository.countByOfficeTypeIgnoreCaseAndOfficeNameIgnoreCaseAndEmploymentStatus(scopeType, scopeOffice, EmploymentStatus.ACTIVE);
			pending = profileApprovalRepository.findPendingByOffice(ApprovalStatus.PENDING, scopeType, scopeOffice).size();
			recentList = employeeProfileRepository.findTop5ByOfficeTypeIgnoreCaseAndOfficeNameIgnoreCaseOrderByCreatedAtDesc(scopeType, scopeOffice);
		} else {
			total = employeeProfileRepository.count();
			active = employeeProfileRepository.countByEmploymentStatus(EmploymentStatus.ACTIVE);
			pending = profileApprovalRepository.countByStatus(ApprovalStatus.PENDING);
			recentList = employeeProfileRepository.findTop5ByOrderByCreatedAtDesc();
		}

		LocalDate today = LocalDate.now();
		LocalDate in30 = today.plusDays(30);
		LocalDate in6Months = today.plusMonths(6);
		LocalDate in12Months = today.plusMonths(12);
		long retiring30 = scopedRetirementCount(scopeType, scopeOffice, today, in30);
		long retiring6Months = scopedRetirementCount(scopeType, scopeOffice, today, in6Months);
		long retiring12Months = scopedRetirementCount(scopeType, scopeOffice, today, in12Months);
		long serviceComplete = scopedServiceBookCount(scopeType, scopeOffice, true);
		long servicePending = Math.max(0, total - serviceComplete);

		List<EmployeeProfileResponse> recentDtos = recentList.stream()
				.map(p -> mapToProfileResponse(p, resolveDisplayApprovalStatus(p.getId())))
				.collect(Collectors.toList());

		return DashboardStatsDto.builder().totalEmployees(total).activeEmployees(active).pendingProfiles(pending)
				.completedProfiles(Math.max(0, total - pending))
				.officeType(scopeType != null ? scopeType : "All Office Types")
				.officeName(scopeOffice != null ? scopeOffice : "All Offices")
				.recentEmployees(recentDtos).retiringWithin30Days(retiring30).retiringWithin6Months(retiring6Months).retiringWithin12Months(retiring12Months)
				.serviceBookComplete(serviceComplete).serviceBookPending(servicePending).build();
	}


	private long scopedRetirementCount(String officeType, String officeName, LocalDate from, LocalDate to) {
		if (officeType == null) return employeeProfileRepository.countByRetirementDateBetween(from, to);
		Specification<EmployeeProfile> spec = (root,q,cb) -> cb.and(cb.equal(cb.lower(root.get("officeType")), officeType.toLowerCase()), cb.equal(cb.lower(root.get("officeName")), officeName.toLowerCase()), cb.greaterThanOrEqualTo(root.get("retirementDate"), from), cb.lessThanOrEqualTo(root.get("retirementDate"), to));
		return employeeProfileRepository.count(spec);
	}

	private long scopedServiceBookCount(String officeType, String officeName, boolean complete) {
		Specification<EmployeeProfile> spec = (root,q,cb) -> {
			var sub = q.subquery(Long.class);
			var h = sub.from(EmployeeServiceHistory.class);
			sub.select(cb.count(h)).where(cb.equal(h.get("employee"), root));
			var serviceExists = complete ? cb.greaterThan(sub, 0L) : cb.equal(sub, 0L);
			if (officeType == null) return serviceExists;
			return cb.and(cb.equal(cb.lower(root.get("officeType")), officeType.toLowerCase()), cb.equal(cb.lower(root.get("officeName")), officeName.toLowerCase()), serviceExists);
		};
		return employeeProfileRepository.count(spec);
	}

	@Transactional(readOnly = true)
	public Page<EmployeeProfileResponse> getEmployeeProfilesFiltered(UserPrincipal userPrincipal, String keyword, String officeType, String officeName, LocalDate retirementFrom, LocalDate retirementTo, String status, String designation, Pageable pageable) {
		if (userPrincipal == null) throw new UnauthorizedAccessException("Authentication is required.");
		Specification<EmployeeProfile> spec = Specification.where(null);
		boolean departmentAdmin = RoleCode.DEPARTMENT_ADMIN.name().equals(userPrincipal.getRoleCode());
		boolean superAdmin = RoleCode.SUPER_ADMIN.name().equals(userPrincipal.getRoleCode());
		if (!superAdmin && departmentAdmin && StringUtils.hasText(userPrincipal.getOfficeType()) && StringUtils.hasText(userPrincipal.getOfficeName())) {
			officeType = userPrincipal.getOfficeType(); officeName = userPrincipal.getOfficeName();
		}
		if (!superAdmin && !departmentAdmin) { validateOfficeScope(userPrincipal); officeType=userPrincipal.getOfficeType(); officeName=userPrincipal.getOfficeName(); }
		if (StringUtils.hasText(officeType)) { final String v=officeType.trim().toLowerCase(); spec=spec.and((r,q,c)->c.equal(c.lower(r.get("officeType")),v)); }
		if (StringUtils.hasText(officeName)) { final String v=officeName.trim().toLowerCase(); spec=spec.and((r,q,c)->c.equal(c.lower(r.get("officeName")),v)); }
		if (StringUtils.hasText(keyword)) { final String v=keyword.trim().toLowerCase(); spec=spec.and((r,q,c)->c.or(c.like(c.lower(r.get("fullName")),"%"+v+"%"),c.like(c.lower(r.get("employeeCode")),"%"+v+"%"),c.like(c.lower(r.get("designation")),"%"+v+"%"),c.like(c.lower(r.get("email")),"%"+v+"%"))); }
		if (retirementFrom != null) spec=spec.and((r,q,c)->c.greaterThanOrEqualTo(r.get("retirementDate"), retirementFrom));
		if (retirementTo != null) spec=spec.and((r,q,c)->c.lessThanOrEqualTo(r.get("retirementDate"), retirementTo));
		if (StringUtils.hasText(designation)) { final String v=designation.trim().toLowerCase(); spec=spec.and((r,q,c)->c.equal(c.lower(r.get("designation")),v)); }
		if (StringUtils.hasText(status)) {
			try { EmploymentStatus es=EmploymentStatus.valueOf(status.toUpperCase()); spec=spec.and((r,q,c)->c.equal(r.get("employmentStatus"),es)); } catch(Exception ignored) {
				try { ApprovalStatus as=ApprovalStatus.valueOf(status.toUpperCase()); spec=spec.and((r,q,c)-> { var sq=q.subquery(Long.class); var a=sq.from(EmployeeProfileApproval.class); sq.select(a.get("employeeProfile").get("id")).where(c.and(c.equal(a.get("employeeProfile"),r),c.equal(a.get("status"),as))); return c.exists(sq); }); } catch(Exception ignored2) {}
			}
		}
		return employeeProfileRepository.findAll(spec, pageable).map(p -> mapToProfileResponse(p, resolveDisplayApprovalStatus(p.getId())));
	}

	@Transactional(readOnly = true)
	public Page<EmployeeProfileResponse> getServiceBookProfiles(UserPrincipal userPrincipal, boolean complete, Pageable pageable) {
		Specification<EmployeeProfile> spec = (root, query, cb) -> {
			var sub = query.subquery(Long.class);
			var h = sub.from(EmployeeServiceHistory.class);
			sub.select(cb.count(h)).where(cb.equal(h.get("employee"), root));
			jakarta.persistence.criteria.Predicate serviceState = complete ? cb.greaterThan(sub, 0L) : cb.equal(sub, 0L);
			if (RoleCode.SUPER_ADMIN.name().equals(userPrincipal.getRoleCode())) return serviceState;
			if (RoleCode.DEPARTMENT_ADMIN.name().equals(userPrincipal.getRoleCode())) {
				if (!StringUtils.hasText(userPrincipal.getOfficeType()) || !StringUtils.hasText(userPrincipal.getOfficeName())) return serviceState;
				return cb.and(serviceState, cb.equal(cb.lower(root.get("officeType")), userPrincipal.getOfficeType().toLowerCase()), cb.equal(cb.lower(root.get("officeName")), userPrincipal.getOfficeName().toLowerCase()));
			}
			return cb.and(serviceState, cb.equal(cb.lower(root.get("officeType")), userPrincipal.getOfficeType().toLowerCase()), cb.equal(cb.lower(root.get("officeName")), userPrincipal.getOfficeName().toLowerCase()));
		};
		return employeeProfileRepository.findAll(spec, pageable).map(p -> mapToProfileResponse(p, resolveDisplayApprovalStatus(p.getId())));
	}

	private void validateOfficeAccess(EmployeeProfile profile, UserPrincipal userPrincipal) {
		if (userPrincipal == null)
			throw new UnauthorizedAccessException("Authentication is required.");

		if (RoleCode.SUPER_ADMIN.name().equals(userPrincipal.getRoleCode())) return;

		if (RoleCode.DEPARTMENT_ADMIN.name().equals(userPrincipal.getRoleCode())) {
			// Department Admins with a signup office scope (Deputy/Assistant Commissioner)
			// are restricted to that office. Department Admins without an office scope
			// retain department-wide visibility.
			if (!StringUtils.hasText(userPrincipal.getOfficeType()) || !StringUtils.hasText(userPrincipal.getOfficeName())) return;
			boolean match = StringUtils.hasText(profile.getOfficeType()) && StringUtils.hasText(profile.getOfficeName())
					&& normalizeScope(profile.getOfficeType()).equalsIgnoreCase(normalizeScope(userPrincipal.getOfficeType()))
					&& normalizeScope(profile.getOfficeName()).equalsIgnoreCase(normalizeScope(userPrincipal.getOfficeName()));
			if (!match) throw new UnauthorizedAccessException("You do not have permission to access employee profiles outside your designated office.");
			return;
		}

		// Employees are strictly read-only and may see only their own profile.
		if (RoleCode.EMPLOYEE.name().equals(userPrincipal.getRoleCode())) {
			String employeeCode = userPrincipal.getEmployeeCode();
			if (employeeCode == null || !employeeCode.equalsIgnoreCase(profile.getEmployeeCode()))
				throw new UnauthorizedAccessException("Access Denied: Employees may view only their own profile.");
			return;
		}

		validateOfficeScope(userPrincipal);
		boolean directMatch = StringUtils.hasText(profile.getOfficeType())
				&& StringUtils.hasText(profile.getOfficeName())
				&& normalizeScope(profile.getOfficeType())
						.equalsIgnoreCase(normalizeScope(userPrincipal.getOfficeType()))
				&& normalizeScope(profile.getOfficeName())
						.equalsIgnoreCase(normalizeScope(userPrincipal.getOfficeName()));
		if (directMatch)
			return;

		// Backward compatibility for existing profiles whose new office scope columns
		// have not been populated yet: use the employee's current posting office.
		boolean postingMatch = serviceHistoryRepository.findByEmployeeIdAndToDateIsNull(profile.getId())
				.map(h -> h.getOffice() != null && h.getOffice().getOfficeType() != null
						&& normalizeScope(h.getOffice().getOfficeType().getCode())
								.equalsIgnoreCase(normalizeScope(userPrincipal.getOfficeType()))
						&& normalizeScope(h.getOffice().getOfficeName())
								.equalsIgnoreCase(normalizeScope(userPrincipal.getOfficeName())))
				.orElse(false);
		if (!postingMatch)
			throw new UnauthorizedAccessException(
					"You do not have permission to access or manage employee profiles outside your designated office.");
	}

	private String normalizeScope(String value) {
		return value == null ? "" : value.trim().replaceAll("\\s+", " ");
	}

	private void validateOfficeScope(UserPrincipal userPrincipal) {
		if (!StringUtils.hasText(userPrincipal.getOfficeType()) || !StringUtils.hasText(userPrincipal.getOfficeName()))
			throw new UnauthorizedAccessException("You are not associated with any office.");
	}

	private void validateOfficeRecordScope(OfficeMaster office, UserPrincipal user) {
		if (office == null)
			throw new BusinessValidationException("Office is required.");
		if (RoleCode.SUPER_ADMIN.name().equals(user.getRoleCode()))
			return;
		if (RoleCode.DEPARTMENT_ADMIN.name().equals(user.getRoleCode()))
			throw new UnauthorizedAccessException(
					"Department Admin has view-only access and cannot manage employee data.");
		validateOfficeScope(user);
		if (!office.getOfficeType().getCode().equalsIgnoreCase(user.getOfficeType())
				|| !office.getOfficeName().equalsIgnoreCase(user.getOfficeName())) {
			throw new UnauthorizedAccessException(
					"You do not have permission to manage employee data outside your designated office.");
		}
	}

	private OfficeMaster resolveScopeOffice(EmployeeProfileRequest request, UserPrincipal userPrincipal) {
		if (RoleCode.SUPER_ADMIN.name().equals(userPrincipal.getRoleCode())) {
			if (request.getOfficeId() == null)
				throw new BusinessValidationException("Office is required when creating an employee.");
			OfficeMaster selected = officeRepository.findById(request.getOfficeId())
					.orElseThrow(() -> new ResourceNotFoundException("Office not found"));
			if (!selected.isActive())
				throw new BusinessValidationException("Office is inactive.");
			return selected;
		}
		validateOfficeScope(userPrincipal);
		if (request.getOfficeId() != null) {
			OfficeMaster selected = officeRepository.findById(request.getOfficeId())
					.orElseThrow(() -> new ResourceNotFoundException("Office not found"));
			if (!selected.isActive())
				throw new BusinessValidationException("Office is inactive.");
			if (!selected.getOfficeType().getCode().equalsIgnoreCase(userPrincipal.getOfficeType())
					|| !selected.getOfficeName().equalsIgnoreCase(userPrincipal.getOfficeName()))
				throw new UnauthorizedAccessException(
						"You do not have permission to manage employee profiles outside your designated office.");
			return selected;
		}
		return officeRepository
				.findByOfficeType_CodeAndOfficeNameAndActiveTrue(userPrincipal.getOfficeType(),
						userPrincipal.getOfficeName())
				.orElseThrow(() -> new ResourceNotFoundException(
						"Your designated office was not found in the office master."));
	}

	/**
	 * Generates the employee identifier as the first two alphabetic characters
	 * of the employee's first name followed by the global sequence number.
	 * Example: Himanshi -> HI-0014.
	 */
	private String generateEmployeeCode(String fullName) {
		String cleanName = fullName == null ? "" : fullName.trim();
		String firstName = cleanName.split("\\s+")[0].replaceAll("[^A-Za-z]", "").toUpperCase(java.util.Locale.ROOT);
		String prefix = firstName.length() >= 2 ? firstName.substring(0, 2) : (firstName + "X").substring(0, 2);
		long sequence = employeeProfileRepository.count() + 1;
		String code;
		do {
			code = String.format("%s-%04d", prefix, sequence++);
		} while (employeeProfileRepository.existsByEmployeeCode(code));
		return code;
	}

	private boolean isRetirementWithin30Days(java.time.LocalDate retirementDate) {
		if (retirementDate == null) {
			return false;
		}

		java.time.LocalDate today = java.time.LocalDate.now();
		java.time.LocalDate warningLimit = today.plusDays(30);

		// Warn only for today through 29 days from today.
		return !retirementDate.isBefore(today) && retirementDate.isBefore(warningLimit);
	}

	private ApprovalStatus resolveDisplayApprovalStatus(Long employeeId) {
		// A pending Office Admin Creater update/delete must be visible as PENDING until the OFFICE_ADMIN_APPROVER
		// decides it.
		if (changeRequestRepository.findFirstByEmployeeIdAndStatusOrderByCreatedAtDesc(employeeId, "PENDING")
				.isPresent()) {
			return ApprovalStatus.PENDING;
		}
		return profileApprovalRepository.findByEmployeeProfileId(employeeId).map(EmployeeProfileApproval::getStatus)
				.orElse(ApprovalStatus.APPROVED);
	}

	private EmployeeProfileResponse mapToProfileResponse(EmployeeProfile p, ApprovalStatus approvalStatus) {
		return EmployeeProfileResponse.builder().id(p.getId()).employeeCode(p.getEmployeeCode())
				.fullName(p.getFullName()).dateOfBirth(p.getDateOfBirth()).gender(p.getGender()).maritalStatus(p.getMaritalStatus()).pwbd(p.isPwbd())
				.disabilityType(p.getDisabilityType()).disabilityPercentage(p.getDisabilityPercentage()).udidNumber(p.getUdidNumber())
				.mobileNo(p.getMobileNo()).email(p.getEmail()).designation(p.getDesignation())
				.fatherName(p.getFatherName()).fatherDob(p.getFatherDob()).motherName(p.getMotherName())
				.motherDob(p.getMotherDob()).spouseName(p.getSpouseName()).spouseDob(p.getSpouseDob())
				.alternateMobileNo(p.getAlternateMobileNo()).personalEmail(p.getPersonalEmail())
				.officialEmail(p.getOfficialEmail()).casteId(p.getCaste() != null ? p.getCaste().getId() : null)
				.casteName(p.getCaste() != null ? p.getCaste().getName() : null)
				.panNumberMasked(mask(p.getPanNumber(), 4))
				.gpfNumberMasked(maskLast(p.getGpfNumber(), 4, "XXXX-"))
				.pranNumberMasked(maskLast(p.getPranNumber(), 4, "XXXX-")).photoStorageKey(p.getPhotoStorageKey())
				.retirementDate(p.getRetirementDate())
				.retirementWithin30Days(isRetirementWithin30Days(p.getRetirementDate())).officeType(p.getOfficeType())
				.accountType(p.getAccountType()).officeName(p.getOfficeName()).joiningDate(p.getJoiningDate())
				.currentDesignationId(currentPosting(p.getId()).map(x -> x.getDesignation().getId()).orElse(null))
				.currentDesignationName(
						currentPosting(p.getId()).map(x -> x.getDesignation().getName()).orElse(p.getDesignation()))
				.currentOfficeId(currentPosting(p.getId())
						.map(x -> x.getOffice() != null ? x.getOffice().getId() : null).orElse(null))
				.currentOfficeName(currentPosting(p.getId())
						.map(x -> x.getOffice() != null ? x.getOffice().getOfficeName() : null).orElse(null))
				.currentLocationId(currentPosting(p.getId())
						.map(x -> x.getLocation() != null ? x.getLocation().getId() : null).orElse(null))
				.currentLocationName(currentPosting(p.getId())
						.map(x -> x.getLocation() != null ? x.getLocation().getLocationName() : null).orElse(null))
				.employeeType(p.getEmployeeType()).address(p.getAddress()).district(p.getDistrict()).state(p.getState())
				.pinCode(p.getPinCode()).emergencyContact(p.getEmergencyContact())
                .additionalAddressType(p.getAdditionalAddressType()).additionalAddress(p.getAdditionalAddress())
                .additionalState(p.getAdditionalState()).additionalDistrict(p.getAdditionalDistrict())
                .additionalPinCode(p.getAdditionalPinCode())
				.employmentStatus(p.getEmploymentStatus()).approvalStatus(approvalStatus)
				.createdByName(p.getCreatedBy() != null ? p.getCreatedBy().getFullName() : "System")
				.createdAt(p.getCreatedAt()).updatedAt(p.getUpdatedAt()).build();
	}

	private java.util.Optional<EmployeeServiceHistory> currentPosting(Long employeeId) {
		return serviceHistoryRepository.findByEmployeeIdAndToDateIsNull(employeeId);
	}

	private String mask(String value, int visible) {
		if (value == null || value.isBlank())
			return null;
		String clean = value.trim();
		if (clean.length() <= visible)
			return "X".repeat(clean.length());
		return "X".repeat(clean.length() - visible) + clean.substring(clean.length() - visible);
	}

	private String maskLast(String value, int visible, String prefix) {
		if (value == null || value.isBlank())
			return null;
		String clean = value.trim();
		if (clean.length() <= visible)
			return "X".repeat(clean.length());
		return prefix + clean.substring(clean.length() - visible);
	}

	@Transactional
	public EmployeeServiceHistoryResponse addServiceHistory(Long employeeId, EmployeeServiceHistoryRequest r,
			UserPrincipal user) {
		EmployeeProfile e = getAuthorizedProfile(employeeId, user);
		businessValidationService.validateServiceHistory(r, e.getJoiningDate(), e.getRetirementDate());
		validateServiceOverlap(employeeId, r.getFromDate(), r.getToDate(), null);
		Designation des = designationRepository.findById(r.getDesignationId())
				.orElseThrow(() -> new ResourceNotFoundException("Designation not found"));
		if (!des.isActive())
			throw new BusinessValidationException("Designation is inactive.");

		OfficeMaster office = officeRepository.findById(r.getOfficeId())
				.orElseThrow(() -> new ResourceNotFoundException("Office not found"));
		if (!office.isActive())
			throw new BusinessValidationException("Office is inactive.");
		if (!StringUtils.hasText(r.getOfficeTypeCode()) || office.getOfficeType() == null
				|| !office.getOfficeType().getCode().equalsIgnoreCase(r.getOfficeTypeCode()))
			throw new BusinessValidationException("Selected Office does not belong to the selected Office Type.");
		Location location = null;
		if (r.getLocationId() != null) {
			location = locationRepository.findById(r.getLocationId())
					.orElseThrow(() -> new ResourceNotFoundException("Location not found"));
			if (!location.isActive())
				throw new BusinessValidationException("Location is inactive.");
		}

        validateRequiredServiceDocuments(r);
        EmployeeServiceHistory h = EmployeeServiceHistory.builder().employee(e).designation(des).accountType(e.getAccountType()).office(office)
				.location(location).fromDate(r.getFromDate()).toDate(r.getToDate()).orderNumber(r.getOrderNumber())
				.orderDate(r.getOrderDate()).remarks(r.getRemarks()).build();
		h = serviceHistoryRepository.save(h);
		if (r.getOrderCopy() != null && !r.getOrderCopy().isEmpty())
			saveOrderCopy(h, e, r.getOrderCopy());
        saveServiceHistoryDocuments(h, e, r);
        h = serviceHistoryRepository.save(h);
        if (r.getToDate() == null) {
			e.setOfficeType(office.getOfficeType().getCode());
			e.setOfficeName(office.getOfficeName());
			e.setDesignation(des.getName());
			serviceHistoryRepository.save(h);
			employeeProfileRepository.save(e);
		}
		auditService.logAction("EMPLOYEE_SERVICE", e.getId(), AuditAction.DESIGNATION_CHANGED, user.getEmail(), null,
				h.getId().toString(), "Service history added");
		return toServiceResponse(h);
	}

	@Transactional
	public EmployeeServiceHistoryResponse updateServiceHistory(Long employeeId, Long recordId,
			EmployeeServiceHistoryRequest r, UserPrincipal user) {
		EmployeeProfile e = getAuthorizedProfile(employeeId, user);
		businessValidationService.validateServiceHistory(r, e.getJoiningDate(), e.getRetirementDate());
		EmployeeServiceHistory h = serviceHistoryRepository.findById(recordId)
				.orElseThrow(() -> new ResourceNotFoundException("Service history record not found"));
		if (!h.getEmployee().getId().equals(e.getId()))
			throw new UnauthorizedAccessException("Record does not belong to this employee.");
		validateServiceOverlap(employeeId, r.getFromDate(), r.getToDate(), recordId);
		Designation d = designationRepository.findById(r.getDesignationId())
				.orElseThrow(() -> new ResourceNotFoundException("Designation not found"));
		if (!d.isActive())
			throw new BusinessValidationException("Designation is inactive.");
		h.setDesignation(d);
		OfficeMaster updatedOffice = r.getOfficeId() == null ? null
				: officeRepository.findById(r.getOfficeId())
						.orElseThrow(() -> new ResourceNotFoundException("Office not found"));
		Location updatedLocation = r.getLocationId() == null ? null
				: locationRepository.findById(r.getLocationId())
						.orElseThrow(() -> new ResourceNotFoundException("Location not found"));
		if (updatedOffice != null && !updatedOffice.isActive())
			throw new BusinessValidationException("Office is inactive.");
		if (updatedOffice != null
				&& (!StringUtils.hasText(r.getOfficeTypeCode()) || updatedOffice.getOfficeType() == null
						|| !updatedOffice.getOfficeType().getCode().equalsIgnoreCase(r.getOfficeTypeCode())))
			throw new BusinessValidationException("Selected Office does not belong to the selected Office Type.");
		if (updatedLocation != null && !updatedLocation.isActive())
			throw new BusinessValidationException("Location is inactive.");
		h.setOffice(updatedOffice);
		h.setLocation(updatedLocation);
		h.setFromDate(r.getFromDate());
		h.setToDate(r.getToDate());
        // Preserve official order data of transfer-created rows on partial edits.
        if (StringUtils.hasText(r.getOrderNumber()) || h.getSourceTransferId() == null)
            h.setOrderNumber(r.getOrderNumber());
        if (r.getOrderDate() != null || h.getSourceTransferId() == null)
            h.setOrderDate(r.getOrderDate());
		h.setRemarks(r.getRemarks());
        if (r.getOrderCopy() != null && !r.getOrderCopy().isEmpty())
            saveOrderCopy(h, e, r.getOrderCopy());
        saveServiceHistoryDocuments(h, e, r);
        h = serviceHistoryRepository.save(h);
        return toServiceResponse(h);
	}

	@Transactional
	public void deleteServiceHistory(Long employeeId, Long recordId, UserPrincipal user) {
		EmployeeProfile e = getAuthorizedProfile(employeeId, user);
		EmployeeServiceHistory h = serviceHistoryRepository.findById(recordId)
				.orElseThrow(() -> new ResourceNotFoundException("Service history record not found"));
		if (!h.getEmployee().getId().equals(e.getId()))
			throw new UnauthorizedAccessException("Record does not belong to this employee.");
		serviceHistoryRepository.delete(h);
	}

	@Transactional(readOnly = true)
	public List<EmployeeServiceHistoryResponse> getServiceHistory(Long id, UserPrincipal user) {
		getAuthorizedProfile(id, user);
		return serviceHistoryRepository.findByEmployeeIdOrderByFromDateDesc(id).stream().map(this::toServiceResponse)
				.toList();
	}

	@Transactional
	public EmployeeSalaryResponse addSalary(Long employeeId, EmployeeSalaryRequest r, UserPrincipal user) {
		EmployeeProfile e = getAuthorizedProfile(employeeId, user);
		businessValidationService.validateSalaryHistory(r, e.getJoiningDate(), e.getRetirementDate());
		validateSalaryOverlap(employeeId, r.getEffectiveFrom(), r.getEffectiveTo(), null);
		EmployeeSalary x = EmployeeSalary.builder().employee(e).basicPay(r.getBasicPay()).gradePay(r.getGradePay())
				.effectiveFrom(r.getEffectiveFrom()).effectiveTo(r.getEffectiveTo()).payScale(r.getPayScale())
				.payLevel(r.getPayLevel()).remarks(r.getRemarks()).build();
		x = salaryRepository.save(x);
		auditService.logAction("EMPLOYEE_SALARY", e.getId(), AuditAction.SALARY_CHANGED, user.getEmail(), null,
				x.getId().toString(), "Salary history added");
		return toSalaryResponse(x);
	}

	@Transactional
	public EmployeeSalaryResponse updateSalary(Long employeeId, Long recordId, EmployeeSalaryRequest r,
			UserPrincipal user) {
		EmployeeProfile e = getAuthorizedProfile(employeeId, user);
		businessValidationService.validateSalaryHistory(r, e.getJoiningDate(), e.getRetirementDate());
		EmployeeSalary x = salaryRepository.findById(recordId)
				.orElseThrow(() -> new ResourceNotFoundException("Salary record not found"));
		if (!x.getEmployee().getId().equals(e.getId()))
			throw new UnauthorizedAccessException("Record does not belong to this employee.");
		validateSalaryOverlap(employeeId, r.getEffectiveFrom(), r.getEffectiveTo(), recordId);
		x.setBasicPay(r.getBasicPay());
		x.setGradePay(r.getGradePay());
		x.setEffectiveFrom(r.getEffectiveFrom());
		x.setEffectiveTo(r.getEffectiveTo());
		x.setPayScale(r.getPayScale());
		x.setPayLevel(r.getPayLevel());
		x.setRemarks(r.getRemarks());
		return toSalaryResponse(salaryRepository.save(x));
	}

	@Transactional
	public void deleteSalary(Long employeeId, Long recordId, UserPrincipal user) {
		EmployeeProfile e = getAuthorizedProfile(employeeId, user);
		EmployeeSalary x = salaryRepository.findById(recordId)
				.orElseThrow(() -> new ResourceNotFoundException("Salary record not found"));
		if (!x.getEmployee().getId().equals(e.getId()))
			throw new UnauthorizedAccessException("Record does not belong to this employee.");
		salaryRepository.delete(x);
	}

	@Transactional(readOnly = true)
	public List<EmployeeSalaryResponse> getSalaryHistory(Long id, UserPrincipal user) {
		getAuthorizedProfile(id, user);
		return salaryRepository.findByEmployeeIdOrderByEffectiveFromDesc(id).stream().map(this::toSalaryResponse)
				.toList();
	}

	@Transactional
	public EmployeeQualificationResponse addQualification(Long employeeId, EmployeeQualificationRequest r,
			UserPrincipal user) {
		EmployeeProfile e = getAuthorizedProfile(employeeId, user);
		businessValidationService.validateQualification(r, e.getJoiningDate(), e.getRetirementDate(), e.getDateOfBirth());
		if (r.getStartDate() != null || r.getEndDate() != null) {
			validateQualificationOverlap(employeeId, r.getStartDate(), r.getEndDate(), null);
		}
		EmployeeQualification x = EmployeeQualification.builder().employee(e)
				.qualificationName(r.getQualificationName()).qualificationType(r.getQualificationType())
				.specialization(r.getSpecialization()).boardUniversity(r.getBoardUniversity())
				.passingYear(r.getPassingYear()).startDate(r.getStartDate()).endDate(r.getEndDate())
				.percentage(r.getPercentage()).grade(r.getGrade()).rollNumber(r.getRollNumber()).build();
		x = qualificationRepository.save(x);
		auditService.logAction("EMPLOYEE_QUALIFICATION", e.getId(), AuditAction.QUALIFICATION_ADDED, user.getEmail(),
				null, x.getId().toString(), "Qualification added");
		return toQualificationResponse(x);
	}

	@Transactional
	public EmployeeQualificationResponse updateQualification(Long employeeId, Long recordId,
			EmployeeQualificationRequest r, UserPrincipal user) {
		EmployeeProfile e = getAuthorizedProfile(employeeId, user);
		businessValidationService.validateQualification(r, e.getJoiningDate(), e.getRetirementDate(), e.getDateOfBirth());
		EmployeeQualification x = qualificationRepository.findById(recordId)
				.orElseThrow(() -> new ResourceNotFoundException("Qualification record not found"));
		if (!x.getEmployee().getId().equals(e.getId()))
			throw new UnauthorizedAccessException("Record does not belong to this employee.");
		if (r.getStartDate() != null || r.getEndDate() != null)
			validateQualificationOverlap(employeeId, r.getStartDate(), r.getEndDate(), recordId);
		x.setQualificationName(r.getQualificationName());
		x.setQualificationType(r.getQualificationType());
		x.setSpecialization(r.getSpecialization());
		x.setBoardUniversity(r.getBoardUniversity());
		x.setPassingYear(r.getPassingYear());
		x.setStartDate(r.getStartDate());
		x.setEndDate(r.getEndDate());
		x.setPercentage(r.getPercentage());
		x.setGrade(r.getGrade());
		x.setRollNumber(r.getRollNumber());
		return toQualificationResponse(qualificationRepository.save(x));
	}

	@Transactional
	public void deleteQualification(Long employeeId, Long recordId, UserPrincipal user) {
		EmployeeProfile e = getAuthorizedProfile(employeeId, user);
		EmployeeQualification x = qualificationRepository.findById(recordId)
				.orElseThrow(() -> new ResourceNotFoundException("Qualification record not found"));
		if (!x.getEmployee().getId().equals(e.getId()))
			throw new UnauthorizedAccessException("Record does not belong to this employee.");
		qualificationRepository.delete(x);
	}

	@Transactional(readOnly = true)
	public List<EmployeeQualificationResponse> getQualifications(Long id, UserPrincipal user) {
		getAuthorizedProfile(id, user);
		return qualificationRepository.findByEmployeeIdOrderByPassingYearDesc(id).stream()
				.map(this::toQualificationResponse).toList();
	}

	@Transactional
	public EmployeeTrainingResponse addTraining(Long employeeId, EmployeeTrainingRequest r, UserPrincipal user) {
		EmployeeProfile e = getAuthorizedProfile(employeeId, user);
		businessValidationService.validateTraining(r, e.getJoiningDate(), e.getRetirementDate(), e.getDateOfBirth());
		if (r.getFromDate() != null || r.getToDate() != null) {
			validateTrainingOverlap(employeeId, r.getFromDate(), r.getToDate(), null);
		}
		EmployeeTraining x = EmployeeTraining.builder().employee(e).trainingName(r.getTrainingName())
				.trainingType(r.getTrainingType()).trainingInstitute(r.getTrainingInstitute()).fromDate(r.getFromDate())
				.toDate(r.getToDate()).certificateNumber(r.getCertificateNumber()).remarks(r.getRemarks()).build();
		x = trainingRepository.save(x);
		auditService.logAction("EMPLOYEE_TRAINING", e.getId(), AuditAction.TRAINING_ADDED, user.getEmail(), null,
				x.getId().toString(), "Training added");
		return toTrainingResponse(x);
	}

	@Transactional
	public EmployeeTrainingResponse updateTraining(Long employeeId, Long recordId, EmployeeTrainingRequest r,
			UserPrincipal user) {
		EmployeeProfile e = getAuthorizedProfile(employeeId, user);
		businessValidationService.validateTraining(r, e.getJoiningDate(), e.getRetirementDate(), e.getDateOfBirth());
		EmployeeTraining x = trainingRepository.findById(recordId)
				.orElseThrow(() -> new ResourceNotFoundException("Training record not found"));
		if (!x.getEmployee().getId().equals(e.getId()))
			throw new UnauthorizedAccessException("Record does not belong to this employee.");
		if (r.getFromDate() != null || r.getToDate() != null)
			validateTrainingOverlap(employeeId, r.getFromDate(), r.getToDate(), recordId);
		x.setTrainingName(r.getTrainingName());
		x.setTrainingType(r.getTrainingType());
		x.setTrainingInstitute(r.getTrainingInstitute());
		x.setFromDate(r.getFromDate());
		x.setToDate(r.getToDate());
		x.setCertificateNumber(r.getCertificateNumber());
		x.setRemarks(r.getRemarks());
		return toTrainingResponse(trainingRepository.save(x));
	}

	@Transactional
	public void deleteTraining(Long employeeId, Long recordId, UserPrincipal user) {
		EmployeeProfile e = getAuthorizedProfile(employeeId, user);
		EmployeeTraining x = trainingRepository.findById(recordId)
				.orElseThrow(() -> new ResourceNotFoundException("Training record not found"));
		if (!x.getEmployee().getId().equals(e.getId()))
			throw new UnauthorizedAccessException("Record does not belong to this employee.");
		trainingRepository.delete(x);
	}

	@Transactional(readOnly = true)
	public List<EmployeeTrainingResponse> getTrainings(Long id, UserPrincipal user) {
		getAuthorizedProfile(id, user);
		return trainingRepository.findByEmployeeIdOrderByFromDateDesc(id).stream().map(this::toTrainingResponse)
				.toList();
	}

	@Transactional
	public EmployeeSkillResponse addSkill(Long employeeId, EmployeeSkillRequest r, UserPrincipal user) {
		EmployeeProfile e = getAuthorizedProfile(employeeId, user);
		businessValidationService.validateSkill(r);
		if (employeeSkillRepository.existsByEmployeeIdAndSkillId(employeeId, r.getSkillId())) {
			throw new BusinessValidationException("This skill is already assigned to the employee.");
		}
		Skill skill = skillRepository.findById(r.getSkillId())
				.orElseThrow(() -> new ResourceNotFoundException("Skill not found"));
		if (!skill.isActive())
			throw new BusinessValidationException("Skill is inactive.");
		if ("OTHERS".equalsIgnoreCase(skill.getCode()) && !StringUtils.hasText(r.getOtherSkill()))
			throw new BusinessValidationException("Other Skill is required when Others is selected.");
		EmployeeSkill x = EmployeeSkill.builder().employee(e).skill(skill).skillLevel(r.getSkillLevel())
				.otherSkill(r.getOtherSkill()).yearsOfExperience(r.getYearsOfExperience()).build();
		x = employeeSkillRepository.save(x);
		return toSkillResponse(x);
	}

	@Transactional
	public EmployeeSkillResponse updateSkill(Long employeeId, Long recordId, EmployeeSkillRequest r,
			UserPrincipal user) {
		EmployeeProfile e = getAuthorizedProfile(employeeId, user);
		businessValidationService.validateSkill(r);
		EmployeeSkill x = employeeSkillRepository.findById(recordId)
				.orElseThrow(() -> new ResourceNotFoundException("Skill record not found"));
		if (!x.getEmployee().getId().equals(e.getId()))
			throw new UnauthorizedAccessException("Record does not belong to this employee.");
		Skill skill = skillRepository.findById(r.getSkillId())
				.orElseThrow(() -> new ResourceNotFoundException("Skill not found"));
		if (!skill.isActive())
			throw new BusinessValidationException("Skill is inactive.");
		if ("OTHERS".equalsIgnoreCase(skill.getCode()) && !StringUtils.hasText(r.getOtherSkill()))
			throw new BusinessValidationException("Other Skill is required when Others is selected.");
		if (employeeSkillRepository.existsByEmployeeIdAndSkillId(employeeId, r.getSkillId())
				&& !x.getSkill().getId().equals(r.getSkillId())) {
			throw new BusinessValidationException("This skill is already assigned to the employee.");
		}
		x.setSkill(skill);
		x.setSkillLevel(r.getSkillLevel());
		x.setOtherSkill(r.getOtherSkill());
		x.setYearsOfExperience(r.getYearsOfExperience());
		return toSkillResponse(employeeSkillRepository.save(x));
	}

	@Transactional
	public void deleteSkill(Long employeeId, Long recordId, UserPrincipal user) {
		EmployeeProfile e = getAuthorizedProfile(employeeId, user);
		EmployeeSkill x = employeeSkillRepository.findById(recordId)
				.orElseThrow(() -> new ResourceNotFoundException("Skill record not found"));
		if (!x.getEmployee().getId().equals(e.getId()))
			throw new UnauthorizedAccessException("Record does not belong to this employee.");
		employeeSkillRepository.delete(x);
	}

	@Transactional(readOnly = true)
	public List<EmployeeSkillResponse> getSkills(Long id, UserPrincipal user) {
		getAuthorizedProfile(id, user);
		return employeeSkillRepository.findByEmployeeId(id).stream().map(this::toSkillResponse).toList();
	}

	@Transactional(readOnly = true)
	public List<com.gov.ems.entity.AuditLog> getAuditHistory(Long id, UserPrincipal user) {
		getAuthorizedProfile(id, user);
		return auditService.getEntityHistory(id);
	}

	@Transactional(readOnly = true)
	public List<EmployeeDocumentResponse> getDocuments(Long id, UserPrincipal user) {
		getAuthorizedProfile(id, user);
		return documentRepository.findByEmployeeIdOrderByCreatedAtDesc(id).stream().map(this::toDocumentResponse)
				.toList();
	}

	@Transactional
	public void updateIdentityInformation(Long employeeId, String panNumber, String gpfNumber, String pranNumber,
			UserPrincipal user) {
		EmployeeProfile p = getAuthorizedProfile(employeeId, user);
		businessValidationService.validateIdentity(panNumber, gpfNumber, pranNumber);
		if (StringUtils.hasText(panNumber) && employeeProfileRepository.existsByPanNumber(panNumber.trim())
				&& !panNumber.trim().equals(p.getPanNumber()))
			throw new BusinessValidationException("PAN is already registered.");
		if (StringUtils.hasText(pranNumber) && employeeProfileRepository.existsByPranNumber(pranNumber.trim())
				&& !pranNumber.trim().equals(p.getPranNumber()))
			throw new BusinessValidationException("PRAN is already registered.");
		p.setPanNumber(StringUtils.hasText(panNumber) ? panNumber.trim() : null);
		p.setGpfNumber(StringUtils.hasText(gpfNumber) ? gpfNumber : null);
		p.setPranNumber(StringUtils.hasText(pranNumber) ? pranNumber.trim() : null);
		p.setUpdatedBy(userRepository.findById(user.getId()).orElse(null));
		employeeProfileRepository.save(p);
		auditService.logAction("EMPLOYEE_IDENTITY", p.getId(), AuditAction.EMPLOYEE_UPDATED, user.getEmail(), null,
				null, "Employee identity information updated");
	}

	@Transactional(readOnly = true)
	public java.util.Map<String, String> getIdentityValues(Long employeeId, UserPrincipal user) {
		EmployeeProfile p = getAuthorizedProfile(employeeId, user);
		return java.util.Map.of("panNumber", p.getPanNumber() == null ? "" : p.getPanNumber(), "gpfNumber",
				p.getGpfNumber() == null ? "" : p.getGpfNumber(), "pranNumber",
				p.getPranNumber() == null ? "" : p.getPranNumber());
	}

	@Transactional(readOnly = true)
	public AddressEmergencyContactRequest getAddressEmergencyContact(Long employeeId, UserPrincipal user) {
		EmployeeProfile p = getAuthorizedProfile(employeeId, user);
		return AddressEmergencyContactRequest.builder().address(p.getAddress()).state(p.getState())
				.district(p.getDistrict()).pinCode(p.getPinCode()).emergencyContact(p.getEmergencyContact())
                .additionalAddressType(p.getAdditionalAddressType()).additionalAddress(p.getAdditionalAddress())
                .additionalState(p.getAdditionalState()).additionalDistrict(p.getAdditionalDistrict())
                .additionalPinCode(p.getAdditionalPinCode()).build();
	}

	@Transactional
	public void updateAddressEmergencyContact(Long employeeId, AddressEmergencyContactRequest request,
			UserPrincipal user) {
		businessValidationService.validateAddressAndEmergencyContact(request);
		EmployeeProfile p = getAuthorizedProfile(employeeId, user);
		AppUser currentUser = userRepository.findById(user.getId())
				.orElseThrow(() -> new ResourceNotFoundException("Current user not found"));
		p.setAddress(request.getAddress());
		p.setState(request.getState());
		p.setDistrict(request.getDistrict());
		p.setPinCode(request.getPinCode());
		p.setEmergencyContact(request.getEmergencyContact());
        p.setAdditionalAddressType(request.getAdditionalAddressType());
        p.setAdditionalAddress(request.getAdditionalAddress());
        p.setAdditionalState(request.getAdditionalState());
        p.setAdditionalDistrict(request.getAdditionalDistrict());
        p.setAdditionalPinCode(request.getAdditionalPinCode());
		p.setUpdatedBy(currentUser);
		employeeProfileRepository.save(p);
		auditService.logAction("EMPLOYEE", p.getId(), AuditAction.PROFILE_UPDATED, user.getEmail(), null,
				p.getEmployeeCode(), "Address & Emergency Contact updated for: " + p.getFullName());
	}

	@Transactional
	public void updateRetirement(Long employeeId, java.time.LocalDate retirementDate, EmploymentStatus status,
			UserPrincipal user) {
		EmployeeProfile p = getAuthorizedProfile(employeeId, user);

		// Never trust a client-calculated retirement date. Recalculate it on the
		// server so every creation/update path persists the same business rule.
		java.time.LocalDate calculatedRetirementDate = businessValidationService
				.calculateRetirementDate(p.getDateOfBirth());
		if (retirementDate != null && !calculatedRetirementDate.equals(retirementDate)) {
			log.warn("Ignoring client retirement date {} for employee {}. Calculated date is {}.", retirementDate,
					employeeId, calculatedRetirementDate);
		}
		p.setRetirementDate(calculatedRetirementDate);
		if (status != null)
			p.setEmploymentStatus(status);
		p.setUpdatedBy(userRepository.findById(user.getId()).orElse(null));
		employeeProfileRepository.save(p);
	}

	@Transactional
	public void updateCurrentPosting(Long employeeId, EmployeeServiceHistoryRequest r, UserPrincipal user) {
		EmployeeProfile p = getAuthorizedProfile(employeeId, user);
		if (r == null || r.getOfficeId() == null) {
			businessValidationService.validateCurrentPosting(r, p.getJoiningDate(), p.getRetirementDate());
		}
		OfficeMaster office = officeRepository.findById(r.getOfficeId())
				.orElseThrow(() -> new ResourceNotFoundException("Office not found"));
		if (office.getOfficeType() != null)
			r.setOfficeTypeCode(office.getOfficeType().getCode());
		if (r.getOfficeTypeCode() != null && ("APPELLATE".equalsIgnoreCase(r.getOfficeTypeCode())
				|| "HEAD_OFFICE".equalsIgnoreCase(r.getOfficeTypeCode())
				|| "HEADOFFICE".equalsIgnoreCase(r.getOfficeTypeCode()))) {
			r.setLocationId(null);
		}
		businessValidationService.validateCurrentPosting(r, p.getJoiningDate(), p.getRetirementDate());
		Designation des = designationRepository.findById(r.getDesignationId())
				.orElseThrow(() -> new ResourceNotFoundException("Designation not found"));
		if (!des.isActive())
			throw new BusinessValidationException("Designation is inactive.");
		Location location = r.getLocationId() == null ? null
				: locationRepository.findById(r.getLocationId())
						.orElseThrow(() -> new ResourceNotFoundException("Location not found"));
		if (office == null)
			throw new BusinessValidationException("Office is required for Current Posting.");
		if (!office.isActive())
			throw new BusinessValidationException("Office is inactive.");
		if (!RoleCode.SUPER_ADMIN.name().equals(user.getRoleCode())
				&& (!office.getOfficeType().getCode().equalsIgnoreCase(user.getOfficeType())
						|| !office.getOfficeName().equalsIgnoreCase(user.getOfficeName())))
			throw new UnauthorizedAccessException(
					"You do not have permission to manage employee profiles outside your designated office.");
		if (location != null && !location.isActive())
			throw new BusinessValidationException("Location is inactive.");
		var current = serviceHistoryRepository.findByEmployeeIdAndToDateIsNull(employeeId);
		if (current.isPresent()) {
			EmployeeServiceHistory h = current.get();
			h.setDesignation(des);
			h.setAccountType(p.getAccountType());
			h.setOffice(office);
			h.setLocation(location);
			h.setFromDate(r.getFromDate());
			h.setToDate(r.getToDate());
            // An approved transfer's sanction is a historical source document.
            // Do not erase it when another profile screen posts an empty field.
            if (StringUtils.hasText(r.getOrderNumber()) || h.getSourceTransferId() == null)
                h.setOrderNumber(r.getOrderNumber());
            if (r.getOrderDate() != null || h.getSourceTransferId() == null)
                h.setOrderDate(r.getOrderDate());
			h.setRemarks(r.getRemarks());
			if (r.getOrderCopy() != null && !r.getOrderCopy().isEmpty())
				saveOrderCopy(h, p, r.getOrderCopy());
			serviceHistoryRepository.save(h);
		} else {
			validateServiceOverlap(employeeId, r.getFromDate(), r.getToDate(), null);
			EmployeeServiceHistory h = EmployeeServiceHistory.builder().employee(p).designation(des).accountType(p.getAccountType()).office(office)
					.location(location).fromDate(r.getFromDate()).toDate(r.getToDate()).orderNumber(r.getOrderNumber())
					.orderDate(r.getOrderDate()).remarks(r.getRemarks()).build();
			if (r.getOrderCopy() != null && !r.getOrderCopy().isEmpty())
				saveOrderCopy(h, p, r.getOrderCopy());
			serviceHistoryRepository.save(h);
		}
		p.setOfficeType(office.getOfficeType().getCode());
		p.setOfficeName(office.getOfficeName());
		p.setDesignation(des.getName());
		p.setUpdatedBy(userRepository.findById(user.getId()).orElse(null));
		employeeProfileRepository.save(p);
	}

	@Transactional(readOnly = true)
	public EmployeeBankDetails getBankDetails(Long employeeId, UserPrincipal user) {
		getAuthorizedProfile(employeeId, user);
		return bankDetailsRepository.findByEmployeeId(employeeId).orElse(null);
	}

	@Transactional
	public void saveBankDetails(Long employeeId, com.gov.ems.dto.employee.EmployeeBankDetailsRequest r,
			UserPrincipal user) {
		EmployeeProfile employee = getAuthorizedProfile(employeeId, user);
		if (r == null || !StringUtils.hasText(r.getAccountNumber()))
			throw new BusinessValidationException("Account Number is required.");
		if (!r.getAccountNumber().trim().matches("^[0-9]{6,50}$"))
			throw new BusinessValidationException("Account Number must contain 6 to 50 digits.");
		if (!StringUtils.hasText(r.getIfscCode())
				|| !r.getIfscCode().trim().toUpperCase(java.util.Locale.ROOT).matches("^[A-Z]{4}0[A-Z0-9]{6}$"))
			throw new BusinessValidationException("Invalid IFSC Code.");
		if (!StringUtils.hasText(r.getBranchName()))
			throw new BusinessValidationException("Branch Name is required.");
		EmployeeBankDetails b = bankDetailsRepository.findByEmployeeId(employeeId)
				.orElseGet(() -> EmployeeBankDetails.builder().employee(employee).build());
		b.setAccountNumber(r.getAccountNumber().trim());
		b.setIfscCode(r.getIfscCode().trim().toUpperCase(java.util.Locale.ROOT));
		b.setBranchName(r.getBranchName().trim());
		bankDetailsRepository.save(b);
	}

    @Transactional(readOnly = true)
    public com.gov.ems.dto.employee.EmployeeFamilyDetailsRequest getFamilyDetails(Long employeeId, UserPrincipal user) {
        EmployeeProfile p = getAuthorizedProfile(employeeId, user);
        return com.gov.ems.dto.employee.EmployeeFamilyDetailsRequest.builder()
                .fatherName(p.getFatherName()).fatherDob(p.getFatherDob())
                .motherName(p.getMotherName()).motherDob(p.getMotherDob())
                .spouseName(p.getSpouseName()).spouseDob(p.getSpouseDob())
                .sons(toFamilyChildRequests(p.getSonChildren()))
                .daughters(toFamilyChildRequests(p.getDaughterChildren()))
                .build();
    }

    private java.util.List<com.gov.ems.dto.employee.EmployeeFamilyChildRequest> toFamilyChildRequests(
            java.util.List<com.gov.ems.entity.EmployeeFamilyChild> children) {
        java.util.List<com.gov.ems.dto.employee.EmployeeFamilyChildRequest> rows = new java.util.ArrayList<>();
        if (children != null) {
            for (var child : children) {
                if (child != null) rows.add(new com.gov.ems.dto.employee.EmployeeFamilyChildRequest(
                        child.getName(), child.getDateOfBirth()));
            }
        }
        return rows;
    }

    @Transactional
    public void saveFamilyDetails(Long employeeId, com.gov.ems.dto.employee.EmployeeFamilyDetailsRequest r,
            UserPrincipal user) {
        EmployeeProfile p = getAuthorizedProfile(employeeId, user);
        // Validate all supplied children before mutating the managed entity.
        var sons = normalizeChildren(r.getSons(), "Son");
        var daughters = normalizeChildren(r.getDaughters(), "Daughter");
        p.setFatherName(StringUtils.hasText(r.getFatherName()) ? r.getFatherName().trim() : null);
        p.setFatherDob(r.getFatherDob());
        p.setMotherName(StringUtils.hasText(r.getMotherName()) ? r.getMotherName().trim() : null);
        p.setMotherDob(r.getMotherDob());
        p.setSpouseName(StringUtils.hasText(r.getSpouseName()) ? r.getSpouseName().trim() : null);
        p.setSpouseDob(r.getSpouseDob());
        p.getSonChildren().clear();
        p.getSonChildren().addAll(sons);
        p.getDaughterChildren().clear();
        p.getDaughterChildren().addAll(daughters);
        employeeProfileRepository.save(p);
    }

    private java.util.List<com.gov.ems.entity.EmployeeFamilyChild> normalizeChildren(
            java.util.List<com.gov.ems.dto.employee.EmployeeFamilyChildRequest> children, String relation) {
        java.util.List<com.gov.ems.entity.EmployeeFamilyChild> result = new java.util.ArrayList<>();
        if (children == null) return result;
        if (children.size() > 30)
            throw new BusinessValidationException("Maximum 30 " + relation.toLowerCase(java.util.Locale.ROOT) + " records allowed.");
        for (var child : children) {
            if (child == null) continue;
            String name = child.getName() == null ? "" : child.getName().trim();
            var dob = child.getDateOfBirth();
            if (name.isEmpty() && dob == null) continue;
            if (name.isEmpty()) throw new BusinessValidationException(relation + " name is required when date of birth is entered.");
            if (name.length() > 100) throw new BusinessValidationException(relation + " name cannot exceed 100 characters.");
            if (dob == null) throw new BusinessValidationException(relation + " date of birth is required for " + name + ".");
            if (dob.isAfter(java.time.LocalDate.now()))
                throw new BusinessValidationException(relation + " date of birth cannot be in the future.");
            result.add(new com.gov.ems.entity.EmployeeFamilyChild(name, dob));
        }
        return result;
    }

	@Transactional(readOnly = true)
	public Path getOrderCopyPath(Long employeeId, Long recordId, UserPrincipal user) {
		EmployeeProfile p = getAuthorizedProfile(employeeId, user);
		EmployeeServiceHistory h = serviceHistoryRepository.findById(recordId)
				.orElseThrow(() -> new ResourceNotFoundException("Transfer history record not found"));
		if (!h.getEmployee().getId().equals(p.getId()) || !StringUtils.hasText(h.getOrderCopyStorageKey()))
			throw new ResourceNotFoundException("Order copy not found");
		Path root = Paths.get(documentStorageRoot).toAbsolutePath().normalize();
		Path target = root.resolve(h.getOrderCopyStorageKey()).normalize();
		if (!target.startsWith(root) || !Files.exists(target))
			throw new ResourceNotFoundException("Order copy not found");
		return target;
	}

    /** Typed order uploads are mandatory for new service-history records, including direct API attempts. */
    private void validateRequiredServiceDocuments(EmployeeServiceHistoryRequest r) {
        if (r == null || r.getTransferOrder() == null || r.getTransferOrder().isEmpty())
            throw new BusinessValidationException("Transfer Order is mandatory in Service History.");
        if (r.getMovementOrder() == null || r.getMovementOrder().isEmpty())
            throw new BusinessValidationException("Movement Order is mandatory in Service History.");
        if (r.getReleaseOrder() == null || r.getReleaseOrder().isEmpty())
            throw new BusinessValidationException("Release Order is mandatory in Service History.");
    }

    private void saveServiceHistoryDocuments(EmployeeServiceHistory history, EmployeeProfile employee,
            EmployeeServiceHistoryRequest request) {
        java.util.Map<String, MultipartFile> incoming = new java.util.LinkedHashMap<>();
        incoming.put("TRANSFER_ORDER", request.getTransferOrder());
        incoming.put("MOVEMENT_ORDER", request.getMovementOrder());
        incoming.put("RELEASE_ORDER", request.getReleaseOrder());
        incoming.put("JOINING_LETTER", request.getJoiningLetter());
        Path root = Paths.get(documentStorageRoot).toAbsolutePath().normalize();
        java.util.List<Path> newFiles = new java.util.ArrayList<>();
        java.util.List<Path> oldFiles = new java.util.ArrayList<>();
        try {
            for (var entry : incoming.entrySet()) {
                MultipartFile file = entry.getValue();
                if (file == null || file.isEmpty()) continue;
                String ct = file.getContentType();
                if (!java.util.Set.of("application/pdf", "image/jpeg", "image/png").contains(ct))
                    throw new BusinessValidationException("Service History documents must be PDF, JPG or PNG.");
                if (file.getSize() == 0 || file.getSize() > 5L * 1024 * 1024)
                    throw new BusinessValidationException("Each Service History attachment must be at most 5 MB.");
                try (java.io.InputStream stream = file.getInputStream()) {
                    byte[] h = stream.readNBytes(8);
                    boolean valid = ("application/pdf".equals(ct) && h.length >= 5 && h[0]=='%' && h[1]=='P' && h[2]=='D' && h[3]=='F' && h[4]=='-')
                            || ("image/jpeg".equals(ct) && h.length >= 3 && (h[0]&255)==255 && (h[1]&255)==216 && (h[2]&255)==255)
                            || ("image/png".equals(ct) && h.length >= 8 && (h[0]&255)==137 && h[1]==80 && h[2]==78 && h[3]==71 && h[4]==13 && h[5]==10 && (h[6]&255)==26 && h[7]==10);
                    if (!valid) throw new BusinessValidationException("File contents do not match PDF/JPG/PNG type.");
                }
                String ext = ct.equals("application/pdf") ? ".pdf" : ct.equals("image/png") ? ".png" : ".jpg";
                Path target = root.resolve("service-history").resolve(employee.getId().toString())
                        .resolve(UUID.randomUUID().toString() + ext).normalize();
                if (!target.startsWith(root)) throw new BusinessValidationException("Invalid document path.");
                Files.createDirectories(target.getParent());
                try (java.io.InputStream data = file.getInputStream()) {
                    Files.copy(data, target);
                }
                newFiles.add(target);
                // Reuse document entities on update to avoid transient UNIQUE constraint clashes.
                var stored = history.getDocuments().stream()
                        .filter(d -> entry.getKey().equals(d.getDocumentType())).findFirst().orElse(null);
                if (stored != null && history.getSourceTransferId() == null) {
                    Path prior = root.resolve(stored.getStorageKey()).normalize();
                    if (prior.startsWith(root)) oldFiles.add(prior);
                }
                if (stored == null) {
                    stored = com.gov.ems.entity.EmployeeServiceHistoryDocument.builder()
                            .history(history).documentType(entry.getKey()).build();
                    history.getDocuments().add(stored);
                }
                String original = file.getOriginalFilename() == null ? "document" : file.getOriginalFilename();
                String cleanName = Paths.get(original.replace('\\','/')).getFileName().toString();
                if (cleanName.length() > 255) cleanName = cleanName.substring(0, 255);
                stored.setStorageKey(root.relativize(target).toString().replace('\\','/'));
                stored.setFileName(cleanName);
                stored.setContentType(ct);
                stored.setFileSize(file.getSize());
                if ("TRANSFER_ORDER".equals(entry.getKey())) {
                    history.setOrderCopyStorageKey(stored.getStorageKey());
                    history.setOrderCopyFileName(stored.getFileName());
                    history.setOrderCopyContentType(ct);
                    history.setOrderCopyFileSize(file.getSize());
                }
            }
        } catch (Exception ex) {
            for (Path path : newFiles) try { Files.deleteIfExists(path); } catch (IOException ignored) { }
            if (ex instanceof BusinessValidationException b) throw b;
            throw new BusinessValidationException("Unable to save Service History documents.");
        }
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override public void afterCompletion(int status) {
                            java.util.List<Path> targets = status == STATUS_COMMITTED ? oldFiles : newFiles;
                            for (Path path : targets) try { Files.deleteIfExists(path); } catch (IOException ignored) { }
                        }
                    });
        }
    }

    @Transactional(readOnly = true)
    public Path getServiceHistoryDocumentPath(Long employeeId, Long recordId, String documentType,
            UserPrincipal user) {
        EmployeeProfile employee = getAuthorizedProfile(employeeId, user);
        EmployeeServiceHistory record = serviceHistoryRepository.findById(recordId)
                .orElseThrow(() -> new ResourceNotFoundException("Service History record not found."));
        if (!record.getEmployee().getId().equals(employee.getId()))
            throw new UnauthorizedAccessException("Document does not belong to this employee.");
        var document = record.getDocuments().stream()
                .filter(doc -> doc.getDocumentType().equals(documentType)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Service History document not found."));
        Path root = Paths.get(documentStorageRoot).toAbsolutePath().normalize();
        Path target = root.resolve(document.getStorageKey()).normalize();
        if (!target.startsWith(root) || !Files.isRegularFile(target))
            throw new ResourceNotFoundException("Service History document file not found.");
        return target;
    }

    private void saveOrderCopy(EmployeeServiceHistory h, EmployeeProfile employee, MultipartFile file) {
		String contentType = file.getContentType() == null ? "application/octet-stream" : file.getContentType();
		if (!java.util.Set.of("image/jpeg", "image/png", "application/pdf").contains(contentType))
			throw new BusinessValidationException("Only JPG, PNG and PDF order copies are allowed.");
		if (file.getSize() > 5L * 1024 * 1024)
			throw new BusinessValidationException("Maximum order copy size is 5 MB.");
		String extension = contentType.equals("application/pdf") ? ".pdf"
				: contentType.equals("image/png") ? ".png" : ".jpg";
		String key = employee.getEmployeeCode() + "/orders/" + UUID.randomUUID() + extension;
		Path root = Paths.get(documentStorageRoot).toAbsolutePath().normalize();
		Path target = root.resolve(key).normalize();
		if (!target.startsWith(root))
			throw new BusinessValidationException("Invalid storage path.");
		try {
			Files.createDirectories(target.getParent());
			Files.copy(file.getInputStream(), target);
			if (StringUtils.hasText(h.getOrderCopyStorageKey()))
				Files.deleteIfExists(root.resolve(h.getOrderCopyStorageKey()).normalize());
		} catch (IOException ex) {
			throw new BusinessValidationException("Unable to store the order copy.");
		}
		h.setOrderCopyStorageKey(key);
		h.setOrderCopyFileName(Paths.get(file.getOriginalFilename() == null ? "order-copy" : file.getOriginalFilename())
				.getFileName().toString());
		h.setOrderCopyContentType(contentType);
		h.setOrderCopyFileSize(file.getSize());
	}

	private EmployeeProfile getAuthorizedProfile(Long id, UserPrincipal user) {
		EmployeeProfile p = employeeProfileRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Employee profile not found with ID: " + id));
		validateOfficeAccess(p, user);
		return p;
	}

	private void validateServiceOverlap(Long employeeId, java.time.LocalDate from, java.time.LocalDate to,
			Long ignoreId) {
		dateRangeValidationService.validateNoOverlap("Service History", from, to, ignoreId,
				serviceHistoryRepository.findByEmployeeIdOrderByFromDateDesc(employeeId));
	}

	private void validateSalaryOverlap(Long employeeId, java.time.LocalDate from, java.time.LocalDate to,
			Long ignoreId) {
		dateRangeValidationService.validateNoOverlap("Salary History", from, to, ignoreId,
				salaryRepository.findByEmployeeIdOrderByEffectiveFromDesc(employeeId));
	}

	private void validateQualificationOverlap(Long employeeId, java.time.LocalDate from, java.time.LocalDate to,
			Long ignoreId) {
		if (from == null && to == null)
			return;
		dateRangeValidationService.validateNoOverlap("Qualification", from, to, ignoreId,
				qualificationRepository.findByEmployeeIdOrderByPassingYearDesc(employeeId));
	}

	private void validateTrainingOverlap(Long employeeId, java.time.LocalDate from, java.time.LocalDate to,
			Long ignoreId) {
		if (from == null && to == null)
			return;
		dateRangeValidationService.validateNoOverlap("Training", from, to, ignoreId,
				trainingRepository.findByEmployeeIdOrderByFromDateDesc(employeeId));
	}

	private EmployeeServiceHistoryResponse toServiceResponse(EmployeeServiceHistory x) {
		return EmployeeServiceHistoryResponse.builder().id(x.getId()).accountType(x.getAccountType()).designationId(x.getDesignation().getId())
				.designationName(x.getDesignation().getName())
				.officeId(x.getOffice() != null ? x.getOffice().getId() : null)
				.officeName(x.getOffice() != null ? x.getOffice().getOfficeName() : null)
				.officeTypeCode(x.getOffice() != null && x.getOffice().getOfficeType() != null
						? x.getOffice().getOfficeType().getCode()
						: null)
				.officeTypeName(x.getOffice() != null && x.getOffice().getOfficeType() != null
						? x.getOffice().getOfficeType().getName()
						: null)
				.locationId(x.getLocation() != null ? x.getLocation().getId() : null)
				.locationName(x.getLocation() != null ? x.getLocation().getLocationName() : null)
				.fromDate(x.getFromDate()).toDate(x.getToDate()).orderNumber(x.getOrderNumber())
				.orderDate(x.getOrderDate()).orderCopyFileName(x.getOrderCopyFileName())
				.orderCopyContentType(x.getOrderCopyContentType()).orderCopyFileSize(x.getOrderCopyFileSize())
                .sourceTransferId(x.getSourceTransferId())
                .documents(x.getDocuments().stream().map(doc ->
                        com.gov.ems.dto.employee.EmployeeServiceHistoryDocumentResponse.builder()
                                .documentType(doc.getDocumentType()).fileName(doc.getFileName())
                                .contentType(doc.getContentType()).fileSize(doc.getFileSize()).build()).toList())
                .remarks(x.getRemarks()).build();
	}

	private EmployeeSalaryResponse toSalaryResponse(EmployeeSalary x) {
		return EmployeeSalaryResponse.builder().id(x.getId()).basicPay(x.getBasicPay()).gradePay(x.getGradePay())
				.effectiveFrom(x.getEffectiveFrom()).effectiveTo(x.getEffectiveTo()).payScale(x.getPayScale())
				.payLevel(x.getPayLevel()).remarks(x.getRemarks()).build();
	}

	private EmployeeQualificationResponse toQualificationResponse(EmployeeQualification x) {
		return EmployeeQualificationResponse.builder().id(x.getId()).qualificationName(x.getQualificationName())
				.qualificationType(x.getQualificationType()).specialization(x.getSpecialization())
				.boardUniversity(x.getBoardUniversity()).passingYear(x.getPassingYear()).startDate(x.getStartDate())
				.endDate(x.getEndDate()).percentage(x.getPercentage()).grade(x.getGrade()).rollNumber(x.getRollNumber())
				.build();
	}

	private EmployeeTrainingResponse toTrainingResponse(EmployeeTraining x) {
		return EmployeeTrainingResponse.builder().id(x.getId()).trainingName(x.getTrainingName())
				.trainingType(x.getTrainingType()).trainingInstitute(x.getTrainingInstitute()).fromDate(x.getFromDate())
				.toDate(x.getToDate()).certificateNumber(x.getCertificateNumber()).remarks(x.getRemarks()).build();
	}

	private EmployeeSkillResponse toSkillResponse(EmployeeSkill x) {
		return EmployeeSkillResponse.builder().id(x.getId()).skillId(x.getSkill().getId())
				.skillCode(x.getSkill().getCode()).skillName(x.getSkill().getName()).skillLevel(x.getSkillLevel())
				.otherSkill(x.getOtherSkill()).yearsOfExperience(x.getYearsOfExperience()).build();
	}

	private EmployeeDocumentResponse toDocumentResponse(EmployeeDocument x) {
		return EmployeeDocumentResponse.builder().id(x.getId()).documentType(x.getDocumentType())
				.documentName(x.getDocumentName()).fileName(x.getFileName()).contentType(x.getContentType())
				.fileSize(x.getFileSize()).documentNumber(x.getDocumentNumber()).documentDate(x.getDocumentDate())
				.createdAt(x.getCreatedAt()).build();
	}

	@Transactional(readOnly = true)
	public Path getDocumentPath(Long employeeId, Long recordId, UserPrincipal user) {
		EmployeeProfile employee = getAuthorizedProfile(employeeId, user);
		EmployeeDocument document = documentRepository.findById(recordId)
				.orElseThrow(() -> new ResourceNotFoundException("Document not found"));
		if (!document.getEmployee().getId().equals(employee.getId()))
			throw new UnauthorizedAccessException("Document does not belong to this employee.");
		Path root = Paths.get(documentStorageRoot).toAbsolutePath().normalize();
		Path target = root.resolve(document.getStorageKey()).normalize();
		if (!target.startsWith(root) || !Files.exists(target))
			throw new ResourceNotFoundException("Document file could not be read");
		return target;
	}

	@Transactional
	public void deleteDocument(Long employeeId, Long recordId, UserPrincipal user) {
		EmployeeProfile e = getAuthorizedProfile(employeeId, user);
		EmployeeDocument d = documentRepository.findById(recordId)
				.orElseThrow(() -> new ResourceNotFoundException("Document not found"));
		if (!d.getEmployee().getId().equals(e.getId()))
			throw new UnauthorizedAccessException("Document does not belong to this employee.");
		try {
			Path root = Paths.get(documentStorageRoot).toAbsolutePath().normalize();
			Path target = root.resolve(d.getStorageKey()).normalize();
			if (target.startsWith(root))
				Files.deleteIfExists(target);
		} catch (java.io.IOException ex) {
			log.warn("Unable to remove document file {}", d.getStorageKey(), ex);
		}
		documentRepository.delete(d);
	}

	@Transactional(readOnly = true)
	public Path getProfilePhotoPath(Long employeeId, UserPrincipal userPrincipal) {
		EmployeeProfile profile = employeeProfileRepository.findById(employeeId)
				.orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
		validateOfficeAccess(profile, userPrincipal);
		if (!StringUtils.hasText(profile.getPhotoStorageKey())) {
			throw new ResourceNotFoundException("Profile photo not found");
		}
		Path root = Paths.get(profilePhotoStorageRoot).toAbsolutePath().normalize();
		Path file = root.resolve(profile.getPhotoStorageKey()).normalize();
		if (!file.startsWith(root) || !Files.exists(file)) {
			throw new ResourceNotFoundException("Profile photo not found");
		}
		return file;
	}

	@Transactional
	public String uploadProfilePhoto(Long employeeId, MultipartFile file, UserPrincipal userPrincipal) {
		EmployeeProfile profile = employeeProfileRepository.findById(employeeId)
				.orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
		validateOfficeAccess(profile, userPrincipal);
		validateProfilePhoto(file);

		try {
			Path root = Paths.get(profilePhotoStorageRoot).toAbsolutePath().normalize();
			Files.createDirectories(root);
			String extension = extensionFor(file);
			String key = UUID.randomUUID().toString() + extension;
			Path target = root.resolve(key).normalize();
			if (!target.startsWith(root))
				throw new BusinessValidationException("Invalid profile photo path");
			Files.copy(file.getInputStream(), target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			if (!Files.exists(target) || Files.size(target) != file.getSize()) {
				Files.deleteIfExists(target);
				throw new IOException("Profile photo was not stored correctly");
			}

			String oldKey = profile.getPhotoStorageKey();
			profile.setPhotoStorageKey(key);
			profile.setUpdatedBy(userRepository.findById(userPrincipal.getId()).orElse(null));
			employeeProfileRepository.save(profile);
			deleteStoredPhoto(root, oldKey);
			return key;
		} catch (IOException ex) {
			log.error("Unable to store profile photo for employee {}", employeeId, ex);
			throw new BusinessValidationException("Unable to save the profile photo. Please try again.");
		}
	}

	@Transactional
	public void removeProfilePhoto(Long employeeId, UserPrincipal userPrincipal) {
		EmployeeProfile profile = employeeProfileRepository.findById(employeeId)
				.orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
		validateOfficeAccess(profile, userPrincipal);
		String oldKey = profile.getPhotoStorageKey();
		profile.setPhotoStorageKey(null);
		profile.setUpdatedBy(userRepository.findById(userPrincipal.getId()).orElse(null));
		employeeProfileRepository.save(profile);
		if (StringUtils.hasText(oldKey))
			deleteStoredPhoto(Paths.get(profilePhotoStorageRoot).toAbsolutePath().normalize(), oldKey);
	}

	private void validateProfilePhoto(MultipartFile file) {
		final long maxPhotoBytes = 5L * 1024 * 1024;
		if (file == null || file.isEmpty()) {
			throw new BusinessValidationException("Please select a profile photo.");
		}
		if (file.getSize() <= 0) {
			throw new BusinessValidationException("The selected photo is empty.");
		}
		if (file.getSize() > maxPhotoBytes) {
			throw new BusinessValidationException("Profile photo must not exceed 5 MB.");
		}

		String type = file.getContentType();
		if (type != null)
			type = type.toLowerCase(java.util.Locale.ROOT).trim();
		if (type != null && !java.util.Set.of("image/jpeg", "image/png", "image/webp").contains(type)) {
			throw new BusinessValidationException("Only JPG, JPEG, PNG and WEBP images are allowed.");
		}

		try {
			byte[] header;
			try (var input = file.getInputStream()) {
				header = input.readNBytes(12);
			}
			boolean jpeg = header.length >= 3 && (header[0] & 0xff) == 0xff && (header[1] & 0xff) == 0xd8
					&& (header[2] & 0xff) == 0xff;
			boolean png = header.length >= 8 && (header[0] & 0xff) == 0x89 && (header[1] & 0xff) == 0x50
					&& (header[2] & 0xff) == 0x4e && (header[3] & 0xff) == 0x47 && (header[4] & 0xff) == 0x0d
					&& (header[5] & 0xff) == 0x0a && (header[6] & 0xff) == 0x1a && (header[7] & 0xff) == 0x0a;
			boolean webp = header.length >= 12 && header[0] == 'R' && header[1] == 'I' && header[2] == 'F'
					&& header[3] == 'F' && header[8] == 'W' && header[9] == 'E' && header[10] == 'B'
					&& header[11] == 'P';
			if (!(jpeg || png || webp)) {
				throw new BusinessValidationException("The selected file is not a valid JPG, PNG or WEBP image.");
			}

			// ImageIO validates JPEG/PNG contents instead of trusting the browser MIME
			// type.
			if (jpeg || png) {
				BufferedImage image = ImageIO.read(file.getInputStream());
				if (image == null || image.getWidth() <= 0 || image.getHeight() <= 0) {
					throw new BusinessValidationException("The selected file is not a readable image.");
				}
			}
		} catch (BusinessValidationException ex) {
			throw ex;
		} catch (IOException ex) {
			log.warn("Profile photo validation failed", ex);
			throw new BusinessValidationException(
					"The selected photo could not be validated. Please choose another image.");
		}
	}

	private String extensionFor(MultipartFile file) {
		String type = file.getContentType();
		if (type != null)
			type = type.toLowerCase(java.util.Locale.ROOT).trim();
		return switch (type == null ? "" : type) {
		case "image/png" -> ".png";
		case "image/webp" -> ".webp";
		default -> ".jpg";
		};
	}

	private void deleteStoredPhoto(Path root, String key) {
		if (!StringUtils.hasText(key))
			return;
		try {
			Path old = root.resolve(key).normalize();
			if (old.startsWith(root))
				Files.deleteIfExists(old);
		} catch (IOException ex) {
			log.warn("Unable to delete previous profile photo {}", key, ex);
		}
	}

	@Transactional
	public EmployeeDocumentResponse updateDocument(Long employeeId, Long recordId, MultipartFile file,
			String documentType, String documentName, String documentNumber, java.time.LocalDate documentDate,
			UserPrincipal user) {
		EmployeeProfile employee = getAuthorizedProfile(employeeId, user);
		businessValidationService.validateDocument(
				EmployeeDocumentRequest.builder().documentType(documentType).documentName(documentName)
						.documentNumber(documentNumber).documentDate(documentDate).file(file).build());
		EmployeeDocument d = documentRepository.findById(recordId)
				.orElseThrow(() -> new ResourceNotFoundException("Document not found"));
		if (!d.getEmployee().getId().equals(employee.getId()))
			throw new UnauthorizedAccessException("Document does not belong to this employee.");
		d.setDocumentType(documentType);
		d.setDocumentName(documentName);
		d.setDocumentNumber(documentNumber);
		d.setDocumentDate(documentDate);
		if (file != null && !file.isEmpty()) {
			String contentType = file.getContentType() == null ? ""
					: file.getContentType().toLowerCase(java.util.Locale.ROOT);
			if (!java.util.Set.of("image/jpeg", "image/png", "application/pdf").contains(contentType))
				throw new BusinessValidationException("Only JPG, PNG and PDF files are allowed.");
			if (file.getSize() > 5L * 1024 * 1024)
				throw new BusinessValidationException("Maximum document size is 5 MB.");
			Path root = Paths.get(documentStorageRoot).toAbsolutePath().normalize();
			String extension = contentType.equals("application/pdf") ? ".pdf"
					: contentType.equals("image/png") ? ".png" : ".jpg";
			String newKey = employee.getEmployeeCode() + "/" + UUID.randomUUID() + extension;
			Path target = root.resolve(newKey).normalize();
			try {
				Files.createDirectories(target.getParent());
				Files.copy(file.getInputStream(), target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
				Path old = root.resolve(d.getStorageKey()).normalize();
				Files.deleteIfExists(old);
			} catch (IOException ex) {
				throw new BusinessValidationException("Unable to replace the document. Please try again.");
			}
			d.setStorageKey(newKey);
			d.setContentType(contentType);
			d.setFileSize(file.getSize());
			d.setFileName(Paths.get(file.getOriginalFilename() == null ? "document" : file.getOriginalFilename())
					.getFileName().toString());
		}
		return toDocumentResponse(documentRepository.save(d));
	}

	public EmployeeDocumentResponse uploadDocument(Long employeeId, MultipartFile file, String documentType,
			String documentName, String documentNumber, java.time.LocalDate documentDate, UserPrincipal user) {
		EmployeeProfile employee = getAuthorizedProfile(employeeId, user);
		if (file == null || file.isEmpty())
			throw new BusinessValidationException("Document file is required.");
		businessValidationService.validateDocument(
				EmployeeDocumentRequest.builder().documentType(documentType).documentName(documentName)
						.documentNumber(documentNumber).documentDate(documentDate).file(file).build());
		String contentType = file.getContentType() == null ? "application/octet-stream" : file.getContentType();
		if (!java.util.Set.of("image/jpeg", "image/png", "application/pdf").contains(contentType))
			throw new BusinessValidationException("Only JPG, PNG and PDF files are allowed.");
		long max = 5L * 1024 * 1024;
		if (file.getSize() > max)
			throw new BusinessValidationException("Maximum document size is 5 MB.");
		String extension = contentType.equals("application/pdf") ? ".pdf"
				: contentType.equals("image/png") ? ".png" : ".jpg";
		String storageKey = employee.getEmployeeCode() + "/" + UUID.randomUUID() + extension;
		try {
			Path target = Paths.get(documentStorageRoot).resolve(storageKey).normalize();
			Path root = Paths.get(documentStorageRoot).toAbsolutePath().normalize();
			if (!target.toAbsolutePath().startsWith(root))
				throw new BusinessValidationException("Invalid storage path.");
			Files.createDirectories(target.getParent());
			Files.copy(file.getInputStream(), target);
			EmployeeDocument d = EmployeeDocument.builder().employee(employee).documentType(documentType)
					.documentName(documentName)
					.fileName(Paths.get(file.getOriginalFilename() == null ? "document" : file.getOriginalFilename())
							.getFileName().toString())
					.storageKey(storageKey).contentType(contentType).fileSize(file.getSize())
					.documentNumber(documentNumber).documentDate(documentDate).build();
			d = documentRepository.save(d);
			auditService.logAction("EMPLOYEE_DOCUMENT", employeeId, AuditAction.DOCUMENT_UPLOADED, user.getEmail(),
					null, d.getId().toString(), "Employee document uploaded");
			return toDocumentResponse(d);
		} catch (java.io.IOException ex) {
			throw new BusinessValidationException("Unable to store document.");
		}
	}

	@Transactional(readOnly = true)
	@Cacheable("states")
	public List<String> getAllActiveStates() {
		return stateRepository.findActiveStateNames();
	}

	@Transactional(readOnly = true)
	@Cacheable("districts")
	public List<String> getAllActiveDistricts() {
		return districtRepository.findActiveDistrictNames();
	}

}
