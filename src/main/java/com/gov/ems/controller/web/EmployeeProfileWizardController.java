package com.gov.ems.controller.web;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.gov.ems.common.enums.EmploymentStatus;
import com.gov.ems.common.enums.Gender;
import com.gov.ems.dto.employee.AddressEmergencyContactRequest;
import com.gov.ems.dto.employee.EmployeeBankDetailsRequest;
import com.gov.ems.dto.employee.EmployeeFamilyDetailsRequest;
import com.gov.ems.dto.employee.EmployeeProfileRequest;
import com.gov.ems.dto.employee.EmployeeProfileResponse;
import com.gov.ems.dto.employee.EmployeeQualificationRequest;
import com.gov.ems.dto.employee.EmployeeSalaryRequest;
import com.gov.ems.dto.employee.EmployeeServiceHistoryRequest;
import com.gov.ems.dto.employee.EmployeeSkillRequest;
import com.gov.ems.dto.employee.EmployeeTrainingRequest;
import com.gov.ems.dto.employee.EmployeeLeaveRequest;
import com.gov.ems.repository.EmployeeLeaveRepository;
import com.gov.ems.repository.LeaveTypeRepository;
import com.gov.ems.service.EmployeeLeaveService;
import com.gov.ems.master.repository.OfficeMasterRepository;
import com.gov.ems.master.repository.OfficeTypeMasterRepository;
import com.gov.ems.repository.CasteRepository;
import com.gov.ems.repository.DesignationRepository;
import com.gov.ems.repository.LocationRepository;
import com.gov.ems.repository.SkillRepository;
import com.gov.ems.security.UserPrincipal;
import com.gov.ems.service.EmployeeProfileService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequestMapping("/employees/{employeeId}/profile")
@Slf4j
@RequiredArgsConstructor
public class EmployeeProfileWizardController {
	private final EmployeeProfileService service;
	private final DesignationRepository designationRepo;
	private final CasteRepository casteRepo;
	private final OfficeMasterRepository officeRepo;
	private final OfficeTypeMasterRepository officeTypeRepo;
	private final LocationRepository locationRepo;
	private final SkillRepository skillRepo;
	private final EmployeeLeaveService leaveService;
	private final LeaveTypeRepository leaveTypeRepo;
	private final EmployeeLeaveRepository leaveRepo;
	private final HttpServletRequest request;

	@org.springframework.beans.factory.annotation.Value("${spring.servlet.multipart.max-file-size:5MB}")
	private String maxProfilePhotoSize;

	@GetMapping
	public String index(@PathVariable Long employeeId) {
		return "redirect:/employees/" + employeeId + "/profile/personal";
	}

	@GetMapping("/photo")
	public ResponseEntity<byte[]> photo(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u) {
		Path path = service.getProfilePhotoPath(id, u);
		try {
			String name = path.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
			MediaType mediaType = name.endsWith(".png") ? MediaType.IMAGE_PNG
					: name.endsWith(".webp") ? MediaType.parseMediaType("image/webp") : MediaType.IMAGE_JPEG;
			return ResponseEntity.ok().contentType(mediaType)
					.cacheControl(org.springframework.http.CacheControl.noCache()).body(Files.readAllBytes(path));
		} catch (java.io.IOException ex) {
			throw new com.gov.ems.exception.ResourceNotFoundException("Profile photo could not be read");
		}
	}

	@PostMapping(value = "/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseBody
	public ResponseEntity<java.util.Map<String, Object>> uploadPhoto(@PathVariable("employeeId") Long id,
			@AuthenticationPrincipal UserPrincipal u,
			@RequestPart(name = "photo", required = true) MultipartFile photo) {
		try {
			String key = service.uploadProfilePhoto(id, photo, u);
			return ResponseEntity.ok(java.util.Map.of("success", true, "message",
					"Profile photo uploaded successfully.", "photoUrl",
					"/employees/" + id + "/profile/photo?v=" + System.currentTimeMillis(), "photoStorageKey", key));
		} catch (com.gov.ems.exception.BusinessValidationException ex) {
			return ResponseEntity.badRequest().body(java.util.Map.of("success", false, "message", ex.getMessage()));
		} catch (com.gov.ems.exception.UnauthorizedAccessException ex) {
			return ResponseEntity.status(403).body(java.util.Map.of("success", false, "message", ex.getMessage()));
		} catch (Exception ex) {
			return ResponseEntity.internalServerError().body(java.util.Map.of("success", false, "message",
					"Unable to save the profile photo. Please check the server logs and try again."));
		}
	}

	@org.springframework.web.bind.annotation.DeleteMapping("/photo")
	@ResponseBody
	public java.util.Map<String, Object> removePhoto(@PathVariable("employeeId") Long id,
			@AuthenticationPrincipal UserPrincipal u) {
		service.removeProfilePhoto(id, u);
		return java.util.Map.of("success", true, "message", "Profile photo removed successfully.");
	}

	@GetMapping("/personal")
	public String personal(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u, Model m) {
		base(id, u, m, "personal");
		m.addAttribute("form", toRequest((EmployeeProfileResponse) m.getAttribute("employee")));
		return page("personal");
	}

	@PostMapping("/personal")
	public String personalSave(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u,
			@Valid @ModelAttribute("form") EmployeeProfileRequest f, BindingResult br,
			@RequestPart(value = "photo", required = false) MultipartFile photo, Model m) {
		log.info("WIZARD_PERSONAL_SAVE_START employeeId={} userId={} hasPhoto={} contentType={}", id, userId(u),
				photo != null && !photo.isEmpty(), photo != null ? photo.getContentType() : "none");

		if (br.hasErrors()) {
			log.warn("WIZARD_PERSONAL_BINDING_VALIDATION_FAILED employeeId={} userId={} errors={}", id, userId(u),
					br.getFieldErrors().stream().map(e -> e.getField() + ": " + e.getDefaultMessage()).toList());
			base(id, u, m, "personal");
			m.addAttribute("errorMessage", "Please correct the highlighted fields before continuing.");
			return page("personal");
		}
		try {
			service.updatePersonalInformation(id, f, u);
			if (photo != null && !photo.isEmpty()) {
				log.info("WIZARD_PERSONAL_PHOTO_SAVE_START employeeId={} userId={} size={}", id, userId(u),
						photo.getSize());
				service.uploadProfilePhoto(id, photo, u);
			}
			log.info("WIZARD_STEP_TRANSITION employeeId={} userId={} from=personal to=identity result=success", id,
					userId(u));
			return isEditMode() ? editGo(id, "personal") : go(id, "address-emergency");
		} catch (Exception e) {
			log.error("WIZARD_PERSONAL_SAVE_FAILED employeeId={} userId={} exceptionType={} message={}", id, userId(u),
					e.getClass().getSimpleName(), e.getMessage(), e);
			m.addAttribute("errorMessage",
					e.getMessage() != null ? e.getMessage() : "Unable to save Personal Information.");
			base(id, u, m, "personal");
			return page("personal");
		}
	}

	@GetMapping("/address-emergency")
	public String addressEmergency(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u,
			Model m) {
		base(id, u, m, "address-emergency");
		var address = service.getAddressEmergencyContact(id, u);
        addExtraLocationOptions(m, address.getAdditionalState(), address.getAdditionalDistrict());
        m.addAttribute("form", address);
		return page("address-emergency");
	}

	@PostMapping("/address-emergency")
	public String addressEmergencySave(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u,
			@Valid @ModelAttribute("form") AddressEmergencyContactRequest f, BindingResult br, Model m) {
		if (br.hasErrors()) {
			base(id, u, m, "address-emergency");
            addExtraLocationOptions(m, f.getAdditionalState(), f.getAdditionalDistrict());
			m.addAttribute("form", f);
			m.addAttribute("errorMessage", "Please correct the highlighted address/contact fields before continuing.");
			return page("address-emergency");
		}
		try {
			service.updateAddressEmergencyContact(id, f, u);
			return isEditMode() ? editGo(id, "address-emergency") : go(id, "identity");
		} catch (Exception e) {
			base(id, u, m, "address-emergency");
            addExtraLocationOptions(m, f.getAdditionalState(), f.getAdditionalDistrict());
			m.addAttribute("form", f);
			m.addAttribute("errorMessage",
					e.getMessage() != null ? e.getMessage() : "Unable to save Address & Emergency Contact.");
			return page("address-emergency");
		}
	}

	@GetMapping("/identity")
	public String identity(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u, Model m) {
		base(id, u, m, "identity");
		m.addAllAttributes(service.getIdentityValues(id, u));
		return page("identity");
	}

	@PostMapping("/identity")
	public String identitySave(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u,
			@RequestParam(required = false) String panNumber, @RequestParam(required = false) String gpfNumber,
			@RequestParam(required = false) String pranNumber, Model m) {
		try {
			service.updateIdentityInformation(id, panNumber, gpfNumber, pranNumber, u);
			return isEditMode() ? editGo(id, "identity") : go(id, "posting");
		} catch (Exception e) {
			base(id, u, m, "identity");
			m.addAllAttributes(service.getIdentityValues(id, u));
			m.addAttribute("errorMessage", e.getMessage());
			return page("identity");
		}
	}

	@GetMapping("/posting")
	public String posting(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u, Model m) {
		base(id, u, m, "posting");
		EmployeeServiceHistoryRequest postingForm = currentPosting(id, u);
		var postingEmployee = service.getEmployeeProfileById(id, u);
        boolean creatorLocked = "OFFICE_ADMIN_CREATER".equals(u.getRoleCode());
        if (creatorLocked) {
            var scopeOffice = officeRepo.findByOfficeType_CodeAndOfficeNameAndActiveTrue(
                    postingEmployee.getOfficeType(), postingEmployee.getOfficeName())
                    .orElseThrow(() -> new com.gov.ems.exception.BusinessValidationException(
                            "Assigned Office Type / Office not found. Contact the administrator."));
            postingForm.setOfficeTypeCode(scopeOffice.getOfficeType().getCode());
            postingForm.setOfficeId(scopeOffice.getId());
        }
        if (postingForm.getFromDate() == null)
            postingForm.setFromDate(postingEmployee.getJoiningDate());
        m.addAttribute("postingOfficeLocked", creatorLocked);
        m.addAttribute("form", postingForm);
		m.addAttribute("officeTypes", officeTypeRepo.findByActiveTrueOrderByDisplayOrderAscNameAsc());
		return page("posting");
	}

	@PostMapping("/posting")
	public String postingSave(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u,
			@Valid @ModelAttribute("form") EmployeeServiceHistoryRequest f, BindingResult br,
			@RequestPart(value = "orderCopy", required = false) MultipartFile orderCopy, Model m) {
        if ("OFFICE_ADMIN_CREATER".equals(u.getRoleCode())) {
            var employee = service.getEmployeeProfileById(id, u);
            var scopeOffice = officeRepo.findByOfficeType_CodeAndOfficeNameAndActiveTrue(
                    employee.getOfficeType(), employee.getOfficeName())
                    .orElseThrow(() -> new com.gov.ems.exception.BusinessValidationException(
                            "Assigned office is missing or inactive."));
            f.setOfficeTypeCode(scopeOffice.getOfficeType().getCode());
            f.setOfficeId(scopeOffice.getId());
        }
        if (orderCopy != null && !orderCopy.isEmpty()) f.setOrderCopy(orderCopy);
        if (br.hasErrors()) {
            base(id, u, m, "posting");
            m.addAttribute("form", f);
            m.addAttribute("postingOfficeLocked", "OFFICE_ADMIN_CREATER".equals(u.getRoleCode()));
            m.addAttribute("officeTypes", officeTypeRepo.findByActiveTrueOrderByDisplayOrderAscNameAsc());
            return page("posting");
        }
		try {
			service.updateCurrentPosting(id, f, u);
			return isEditMode() ? editGo(id, "posting") : go(id, "service-history");
		} catch (Exception e) {
			m.addAttribute("errorMessage", e.getMessage());
            base(id, u, m, "posting");
            m.addAttribute("form", f);
            m.addAttribute("postingOfficeLocked", "OFFICE_ADMIN_CREATER".equals(u.getRoleCode()));
            m.addAttribute("officeTypes", officeTypeRepo.findByActiveTrueOrderByDisplayOrderAscNameAsc());
			return page("posting");
		}
	}

	@GetMapping("/service-history")
	public String history(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u,
			@RequestParam(required = false) Long editId, Model m) {
		base(id, u, m, "service-history");
		m.addAttribute("records", service.getServiceHistory(id, u));
		// editId is supplied by the tab link; prefill the selected row
		m.addAttribute("editId", editId);
		m.addAttribute("officeTypes", officeTypeRepo.findByActiveTrueOrderByDisplayOrderAscNameAsc());
		m.addAttribute("allOffices", officeRepo.findByActiveTrueOrderByDisplayOrderAscOfficeNameAsc());
		m.addAttribute("allLocations", locationRepo.findByActiveTrueOrderByLocationNameAsc());
		EmployeeServiceHistoryRequest hf = new EmployeeServiceHistoryRequest();
		var employeeResponse = service.getEmployeeProfileById(id, u);
		if (editId != null)
			service.getServiceHistory(id, u).stream().filter(x -> editId.equals(x.getId())).findFirst().ifPresent(x -> {
				hf.setRecordId(x.getId());
				hf.setDesignationId(x.getDesignationId());
				hf.setOfficeId(x.getOfficeId());
				hf.setOfficeTypeCode(x.getOfficeTypeCode());
				hf.setLocationId(x.getLocationId());
				hf.setFromDate(x.getFromDate());
				hf.setToDate(x.getToDate());
				hf.setOrderNumber(x.getOrderNumber());
				hf.setOrderDate(x.getOrderDate());
				hf.setRemarks(x.getRemarks());
			});
		m.addAttribute("form", hf);
		return page("service-history");
	}

	@PostMapping("/service-history")
	public String historySave(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u,
			@Valid @ModelAttribute("form") EmployeeServiceHistoryRequest f, BindingResult br,
			@RequestPart(value = "orderCopy", required = false) MultipartFile orderCopy,
            @RequestPart(value = "transferOrder", required = false) MultipartFile transferOrder,
            @RequestPart(value = "movementOrder", required = false) MultipartFile movementOrder,
            @RequestPart(value = "releaseOrder", required = false) MultipartFile releaseOrder,
            @RequestPart(value = "joiningLetter", required = false) MultipartFile joiningLetter,
            @RequestParam(value = "action", defaultValue = "continue") String action, Model m) {
		// Multipart files are not bound automatically to the @ModelAttribute field.
		// Explicitly attach Order Copy so Save & Continue persists it.
		if (orderCopy != null && !orderCopy.isEmpty()) f.setOrderCopy(orderCopy);
        f.setTransferOrder(transferOrder);
        f.setMovementOrder(movementOrder);
        f.setReleaseOrder(releaseOrder);
        f.setJoiningLetter(joiningLetter);
		if (br.hasErrors()) {
			return history(id, u, f.getRecordId(), m);
		}
		try {
			if (isBlankServiceHistory(f)) {
				return isEditMode() ? editGo(id, "service-history")
						: ("add".equalsIgnoreCase(action) ? go(id, "service-history") : go(id, "salary"));
			}
			if (f.getRecordId() == null)
				service.addServiceHistory(id, f, u);
			else
				service.updateServiceHistory(id, f.getRecordId(), f, u);
			return isEditMode() ? editGo(id, "service-history")
					: ("add".equalsIgnoreCase(action) ? go(id, "service-history") : go(id, "salary"));
		} catch (Exception e) {
			m.addAttribute("errorMessage", e.getMessage());
			return history(id, u, f.getRecordId(), m);
		}
	}

	@GetMapping("/salary")
	public String salary(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u,
			@RequestParam(required = false) Long editId, Model m) {
		base(id, u, m, "salary");
		m.addAttribute("records", service.getSalaryHistory(id, u));
		m.addAttribute("editId", editId);
		EmployeeSalaryRequest sf = new EmployeeSalaryRequest();
		if (editId != null)
			service.getSalaryHistory(id, u).stream().filter(x -> editId.equals(x.getId())).findFirst().ifPresent(x -> {
				sf.setRecordId(x.getId());
				sf.setBasicPay(x.getBasicPay());
				sf.setGradePay(x.getGradePay());
				sf.setEffectiveFrom(x.getEffectiveFrom());
				sf.setEffectiveTo(x.getEffectiveTo());
				sf.setPayScale(x.getPayScale());
				sf.setPayLevel(x.getPayLevel());
				sf.setRemarks(x.getRemarks());
			});
		m.addAttribute("form", sf);
		return page("salary");
	}

	@PostMapping("/salary")
	public String salarySave(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u,
			@Valid @ModelAttribute("form") EmployeeSalaryRequest f, BindingResult br,
			@RequestParam(value = "action", defaultValue = "continue") String action, Model m) {
		if (br.hasErrors())
			return salary(id, u, f.getRecordId(), m);
		try {
			if (isBlankSalary(f))
				return isEditMode() ? editGo(id, "salary")
						: ("add".equalsIgnoreCase(action) ? go(id, "salary") : go(id, "qualifications"));
			if (f.getRecordId() == null)
				service.addSalary(id, f, u);
			else
				service.updateSalary(id, f.getRecordId(), f, u);
			return isEditMode() ? editGo(id, "salary")
					: ("add".equalsIgnoreCase(action) ? go(id, "salary") : go(id, "qualifications"));
		} catch (Exception e) {
			m.addAttribute("errorMessage", e.getMessage());
			return salary(id, u, f.getRecordId(), m);
		}
	}

	@GetMapping("/qualifications")
	public String qualifications(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u,
			@RequestParam(required = false) Long editId, Model m) {
		base(id, u, m, "qualifications");
		m.addAttribute("records", service.getQualifications(id, u));
		m.addAttribute("editId", editId);
		EmployeeQualificationRequest qf = new EmployeeQualificationRequest();
		if (editId != null)
			service.getQualifications(id, u).stream().filter(x -> editId.equals(x.getId())).findFirst().ifPresent(x -> {
				qf.setRecordId(x.getId());
				qf.setQualificationName(x.getQualificationName());
				qf.setQualificationType(x.getQualificationType());
				qf.setSpecialization(x.getSpecialization());
				qf.setBoardUniversity(x.getBoardUniversity());
				qf.setPassingYear(x.getPassingYear());
				qf.setStartDate(x.getStartDate());
				qf.setEndDate(x.getEndDate());
				qf.setPercentage(x.getPercentage());
				qf.setGrade(x.getGrade());
				qf.setRollNumber(x.getRollNumber());
			});
		m.addAttribute("form", qf);
		return page("qualifications");
	}

	@PostMapping("/qualifications")
	public String qualificationsSave(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u,
			@Valid @ModelAttribute("form") EmployeeQualificationRequest f, BindingResult br,
			@RequestParam(value = "action", defaultValue = "continue") String action, Model m) {
		if (br.hasErrors())
			return qualifications(id, u, f.getRecordId(), m);
		try {
			if (isBlankQualification(f))
				return isEditMode() ? editGo(id, "qualifications")
						: ("add".equalsIgnoreCase(action) ? go(id, "qualifications") : go(id, "training-skills"));
			if (f.getRecordId() == null)
				service.addQualification(id, f, u);
			else
				service.updateQualification(id, f.getRecordId(), f, u);
			return isEditMode() ? editGo(id, "qualifications")
					: ("add".equalsIgnoreCase(action) ? go(id, "qualifications") : go(id, "training-skills"));
		} catch (Exception e) {
			m.addAttribute("errorMessage", e.getMessage());
			return qualifications(id, u, f.getRecordId(), m);
		}
	}

	@GetMapping("/training-skills")
	public String ts(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u,
			@RequestParam(required = false) Long editTrainingId, @RequestParam(required = false) Long editSkillId,
			Model m) {
		base(id, u, m, "training-skills");
		m.addAttribute("trainings", service.getTrainings(id, u));
		m.addAttribute("skills", service.getSkills(id, u));
		m.addAttribute("editTrainingId", editTrainingId);
		m.addAttribute("editSkillId", editSkillId);
		EmployeeTrainingRequest tf = new EmployeeTrainingRequest();
		if (editTrainingId != null)
			service.getTrainings(id, u).stream().filter(x -> editTrainingId.equals(x.getId())).findFirst()
					.ifPresent(x -> {
						tf.setRecordId(x.getId());
						tf.setTrainingName(x.getTrainingName());
						tf.setTrainingType(x.getTrainingType());
						tf.setTrainingInstitute(x.getTrainingInstitute());
						tf.setFromDate(x.getFromDate());
						tf.setToDate(x.getToDate());
						tf.setCertificateNumber(x.getCertificateNumber());
						tf.setRemarks(x.getRemarks());
					});
		EmployeeSkillRequest sf = new EmployeeSkillRequest();
		if (editSkillId != null)
			service.getSkills(id, u).stream().filter(x -> editSkillId.equals(x.getId())).findFirst().ifPresent(x -> {
				sf.setRecordId(x.getId());
				sf.setSkillId(x.getSkillId());
				sf.setSkillLevel(x.getSkillLevel());
				sf.setOtherSkill(x.getOtherSkill());
				sf.setYearsOfExperience(x.getYearsOfExperience());
			});
		m.addAttribute("trainingForm", tf);
		m.addAttribute("skillForm", sf);
		m.addAttribute("skillsMaster", skillRepo.findByActiveTrueOrderByDisplayOrderAscNameAsc());
		return page("training-skills");
	}

	@PostMapping("/training-skills/training")
	public String training(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u,
			@Valid @ModelAttribute("trainingForm") EmployeeTrainingRequest f, BindingResult br,
			@RequestParam(value = "action", defaultValue = "add") String action, Model m) {
		if (br.hasErrors())
			return ts(id, u, f.getRecordId(), null, m);
		try {
			if (f.getRecordId() == null)
				service.addTraining(id, f, u);
			else
				service.updateTraining(id, f.getRecordId(), f, u);
			return isEditMode() ? editGo(id, "training-skills")
					: ("continue".equalsIgnoreCase(action) ? go(id, "bank-details") : go(id, "training-skills"));
		} catch (Exception e) {
			m.addAttribute("errorMessage", e.getMessage());
			return ts(id, u, f.getRecordId(), null, m);
		}
	}

	@PostMapping("/training-skills/skill")
	public String skill(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u,
			@Valid @ModelAttribute("skillForm") EmployeeSkillRequest f, BindingResult br, Model m) {
		if (br.hasErrors())
			return ts(id, u, null, f.getRecordId(), m);
		try {
			if (f.getRecordId() == null)
				service.addSkill(id, f, u);
			else
				service.updateSkill(id, f.getRecordId(), f, u);
			return go(id, "training-skills");
		} catch (Exception e) {
			m.addAttribute("errorMessage", e.getMessage());
			return ts(id, u, null, f.getRecordId(), m);
		}
	}

	@GetMapping("/bank-details")
	public String bankDetails(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u, Model m) {
		base(id, u, m, "bank-details");
		var b = service.getBankDetails(id, u);
		EmployeeBankDetailsRequest form = b == null ? new EmployeeBankDetailsRequest()
				: EmployeeBankDetailsRequest.builder().accountNumber(b.getAccountNumber()).ifscCode(b.getIfscCode())
						.branchName(b.getBranchName()).build();
		m.addAttribute("form", form);
		return page("bank-details");
	}

	@PostMapping("/bank-details")
	public String bankDetailsSave(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u,
			@Valid @ModelAttribute("form") EmployeeBankDetailsRequest f, BindingResult br, Model m) {
		if (br.hasErrors()) {
			base(id, u, m, "bank-details");
			m.addAttribute("form", f);
			return page("bank-details");
		}
		try {
			service.saveBankDetails(id, f, u);
			return isEditMode() ? editGo(id, "bank-details") : go(id, "family-details");
		} catch (Exception e) {
			base(id, u, m, "bank-details");
			m.addAttribute("form", f);
			m.addAttribute("errorMessage", e.getMessage());
			return page("bank-details");
		}
	}

	@GetMapping("/family-details")
	public String familyDetails(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u,
			Model m) {
		base(id, u, m, "family-details");
		m.addAttribute("form", service.getFamilyDetails(id, u));
		return page("family-details");
	}

	@PostMapping("/family-details")
	public String familyDetailsSave(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u,
			@ModelAttribute("form") EmployeeFamilyDetailsRequest f, Model m) {
		try {
			service.saveFamilyDetails(id, f, u);
			return isEditMode() ? editGo(id, "family-details") : go(id, "documents");
		} catch (Exception e) {
			base(id, u, m, "family-details");
			m.addAttribute("form", f);
			m.addAttribute("errorMessage", e.getMessage());
			return page("family-details");
		}
	}

	@GetMapping("/service-history/{recordId}/documents/{documentType}")
    public ResponseEntity<byte[]> serviceHistoryDocument(@PathVariable("employeeId") Long id,
            @PathVariable Long recordId, @PathVariable String documentType,
            @AuthenticationPrincipal UserPrincipal u) {
        Path path = service.getServiceHistoryDocumentPath(id, recordId, documentType, u);
        try {
            String n = path.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
            MediaType type = n.endsWith(".pdf") ? MediaType.APPLICATION_PDF
                    : n.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
            return ResponseEntity.ok().contentType(type).header(
                    org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
                    org.springframework.http.ContentDisposition.attachment().filename(path.getFileName().toString()).build().toString())
                    .body(Files.readAllBytes(path));
        } catch (java.io.IOException ex) {
            throw new com.gov.ems.exception.ResourceNotFoundException("Service History document could not be read.");
        }
    }

    @GetMapping("/service-history/{recordId}/order-copy")
	public ResponseEntity<byte[]> orderCopy(@PathVariable("employeeId") Long id, @PathVariable Long recordId,
			@AuthenticationPrincipal UserPrincipal u) {
		Path path = service.getOrderCopyPath(id, recordId, u);
		try {
			String n = path.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
			MediaType type = n.endsWith(".pdf") ? MediaType.APPLICATION_PDF
					: n.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
			String downloadName = path.getFileName().toString();
			return ResponseEntity.ok().contentType(type).header(
					org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
					org.springframework.http.ContentDisposition.attachment().filename(downloadName).build().toString())
					.body(Files.readAllBytes(path));
		} catch (Exception e) {
			throw new com.gov.ems.exception.ResourceNotFoundException("Order copy could not be read");
		}
	}

	@GetMapping("/documents")
	public String docs(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u,
			@RequestParam(required = false) Long editId, Model m) {
		base(id, u, m, "documents");
		m.addAttribute("records", service.getDocuments(id, u));
		m.addAttribute("editId", editId);
		if (editId != null)
			service.getDocuments(id, u).stream().filter(x -> editId.equals(x.getId())).findFirst().ifPresent(x -> {
				m.addAttribute("editDocument", x);
			});
		return page("documents");
	}

	@GetMapping("/documents/{recordId}/file")
	public ResponseEntity<byte[]> documentFile(@PathVariable("employeeId") Long id, @PathVariable Long recordId,
			@AuthenticationPrincipal UserPrincipal u) {
		Path path = service.getDocumentPath(id, recordId, u);
		try {
			String name = path.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
			MediaType type = name.endsWith(".pdf") ? MediaType.APPLICATION_PDF
					: name.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
			return ResponseEntity.ok().contentType(type).cacheControl(org.springframework.http.CacheControl.noCache())
					.body(Files.readAllBytes(path));
		} catch (java.io.IOException ex) {
			throw new com.gov.ems.exception.ResourceNotFoundException("Document file could not be read");
		}
	}

	@GetMapping("/documents/delete")
	public String deleteDoc(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u,
			@RequestParam Long recordId, RedirectAttributes ra) {
		try {
			service.deleteDocument(id, recordId, u);
			ra.addFlashAttribute("successMessage", "Document deleted successfully.");
		} catch (Exception e) {
			ra.addFlashAttribute("errorMessage", e.getMessage());
		}
		return go(id, "documents");
	}

	@PostMapping("/documents")
	public String doc(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u,
			@RequestPart(name = "file", required = false) MultipartFile file, @RequestParam String documentType,
			@RequestParam(value = "action", defaultValue = "continue") String action,
			@RequestParam(required = false) Long recordId, @RequestParam(required = false) String documentName,
			@RequestParam(required = false) String documentNumber,
			@RequestParam(required = false) LocalDate documentDate, RedirectAttributes ra) {
		try {
			boolean continueToRetirement = "continue".equalsIgnoreCase(action);
			if (recordId == null && (file == null || file.isEmpty())) {
				return isEditMode() ? editGo(id, "documents")
						: (continueToRetirement ? go(id, "retirement") : go(id, "documents"));
			}
			if (recordId == null) {
				service.uploadDocument(id, file, documentType, documentName, documentNumber, documentDate, u);
			} else {
				service.updateDocument(id, recordId, file, documentType, documentName, documentNumber, documentDate, u);
			}
			if (isEditMode()) {
				return editGo(id, "documents");
			}
			return continueToRetirement ? go(id, "retirement") : go(id, "documents");
		} catch (Exception e) {
			ra.addFlashAttribute("errorMessage", e.getMessage());
			return go(id, "documents");
		}
	}

	@GetMapping("/retirement")
	public String retirement(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u, Model m) {
		base(id, u, m, "retirement");
		return page("retirement");
	}

	@PostMapping("/retirement")
	public String retirementSave(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u,
			@RequestParam(required = false) LocalDate retirementDate,
			@RequestParam(required = false) EmploymentStatus employmentStatus) {
		service.updateRetirement(id, retirementDate, employmentStatus, u);
		return isEditMode() ? editGo(id, "retirement") : go(id, "review");
	}

	@GetMapping("/leaves")
	public String leaves(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u, Model m) {
		m.addAttribute("employeeId", id); m.addAttribute("leaveTypes", leaveTypeRepo.findByActiveTrueOrderByDisplayOrderAscNameAsc()); m.addAttribute("leaves", leaveService.list(id,u)); return "employee/wizard/leaves";
	}

	@PostMapping("/leaves")
	public String leavesSave(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u, @ModelAttribute EmployeeLeaveRequest form, RedirectAttributes ra) {
		try { leaveService.apply(id, form, u); ra.addFlashAttribute("successMessage", "Leave request submitted and is pending approval."); } catch(Exception ex) { ra.addFlashAttribute("errorMessage", ex.getMessage()); } return "redirect:/employees/"+id+"/profile/leaves";
	}

	@GetMapping("/review")
	public String review(@PathVariable("employeeId") Long id, @AuthenticationPrincipal UserPrincipal u, Model m) {
		base(id, u, m, "review");
		m.addAttribute("serviceHistory", service.getServiceHistory(id, u));
		m.addAttribute("salaryHistory", service.getSalaryHistory(id, u));
		m.addAttribute("qualifications", service.getQualifications(id, u));
		m.addAttribute("trainings", service.getTrainings(id, u));
		m.addAttribute("skills", service.getSkills(id, u));
		m.addAttribute("documents", service.getDocuments(id, u));
        m.addAttribute("bankDetails", service.getBankDetails(id, u));
        m.addAttribute("familyDetails", service.getFamilyDetails(id, u));
		return page("review");
	}

	private boolean isBlankServiceHistory(EmployeeServiceHistoryRequest r) {
		return r == null || (r.getRecordId() == null && r.getOfficeTypeCode() == null && r.getDesignationId() == null
				&& r.getOfficeId() == null && r.getLocationId() == null && r.getFromDate() == null
				&& r.getToDate() == null && (r.getOrderNumber() == null || r.getOrderNumber().isBlank())
				&& r.getOrderDate() == null && (r.getRemarks() == null || r.getRemarks().isBlank())
                && (r.getTransferOrder() == null || r.getTransferOrder().isEmpty())
                && (r.getMovementOrder() == null || r.getMovementOrder().isEmpty())
                && (r.getReleaseOrder() == null || r.getReleaseOrder().isEmpty())
                && (r.getJoiningLetter() == null || r.getJoiningLetter().isEmpty()));
	}

	private boolean isBlankSalary(EmployeeSalaryRequest r) {
		return r == null || (r.getRecordId() == null && r.getBasicPay() == null && r.getGradePay() == null
				&& r.getEffectiveFrom() == null && r.getEffectiveTo() == null
				&& (r.getPayScale() == null || r.getPayScale().isBlank())
				&& (r.getPayLevel() == null || r.getPayLevel().isBlank())
				&& (r.getRemarks() == null || r.getRemarks().isBlank()));
	}

	private boolean isBlankQualification(EmployeeQualificationRequest r) {
		return r == null || (r.getRecordId() == null
				&& (r.getQualificationName() == null || r.getQualificationName().isBlank())
				&& r.getQualificationType() == null && r.getSpecialization() == null && r.getBoardUniversity() == null
				&& r.getPassingYear() == null && r.getStartDate() == null && r.getEndDate() == null
				&& r.getPercentage() == null && r.getGrade() == null && r.getRollNumber() == null);
	}

	private void base(Long id, UserPrincipal u, Model m) {
		base(id, u, m, null);
	}

	private void base(Long id, UserPrincipal u, Model m, String step) {
		var p = service.getEmployeeProfileById(id, u);
		m.addAttribute("user", u);
		m.addAttribute("employee", p);
		m.addAttribute("employeeId", id);
		m.addAttribute("step", step);
		m.addAttribute("editMode", isEditMode());
		m.addAttribute("genders", Gender.values());
		m.addAttribute("employmentStatuses", EmploymentStatus.values());
		m.addAttribute("designations", designationRepo.findByActiveTrueOrderByDisplayOrderAscNameAsc());
		m.addAttribute("castes", casteRepo.findByActiveTrueOrderByDisplayOrderAscNameAsc());
		var officeOptions = officeRepo.findByActiveTrueOrderByOfficeNameAsc().stream()
				.filter(x -> "SUPER_ADMIN".equals(u.getRoleCode())
						|| (x.getOfficeType() != null && x.getOfficeType().getCode().equalsIgnoreCase(u.getOfficeType())
						&& x.getOfficeName().equalsIgnoreCase(u.getOfficeName())))
				.collect(java.util.stream.Collectors.toMap(com.gov.ems.master.entity.OfficeMaster::getOfficeName,
						x -> x, (a, b) -> a, java.util.LinkedHashMap::new)).values();
		m.addAttribute("offices", officeOptions);
		m.addAttribute("locations",
				locationRepo.findByActiveTrueOrderByLocationNameAsc().stream()
						.collect(java.util.stream.Collectors.toMap(com.gov.ems.entity.Location::getLocationName, x -> x,
								(a, b) -> a, java.util.LinkedHashMap::new))
						.values());
		addLocationOptions(m, p.getState(), p.getDistrict());
		java.util.Map<String, String> sectionStatus = new java.util.LinkedHashMap<>();
		var serviceRows = service.getServiceHistory(id, u);
		var salaryRows = service.getSalaryHistory(id, u);
		var qualificationRows = service.getQualifications(id, u);
		var trainingRows = service.getTrainings(id, u);
		var skillRows = service.getSkills(id, u);
		var documentRows = service.getDocuments(id, u);
		sectionStatus.put("personal", hasText(p.getFullName()) && p.getDateOfBirth() != null && p.getGender() != null
				&& hasText(p.getMobileNo()) ? "complete" : "incomplete");
		sectionStatus.put("address-emergency",
				hasText(p.getAddress()) && hasText(p.getState()) && hasText(p.getDistrict()) && hasText(p.getPinCode())
						? "complete"
						: "not-started");
		sectionStatus.put("identity", hasText(p.getPanNumberMasked()) || hasText(p.getGpfNumberMasked())
				|| hasText(p.getPranNumberMasked()) ? "complete" : "not-started");
		sectionStatus.put("posting",
				serviceRows.stream().anyMatch(x -> x.getToDate() == null) ? "complete" : "incomplete");
		sectionStatus.put("service-history", !serviceRows.isEmpty() ? "complete" : "not-started");
		sectionStatus.put("salary", !salaryRows.isEmpty() ? "complete" : "not-started");
		sectionStatus.put("qualifications", !qualificationRows.isEmpty() ? "complete" : "not-started");
		sectionStatus.put("training-skills",
				(!trainingRows.isEmpty() || !skillRows.isEmpty()) ? "complete" : "not-started");
		sectionStatus.put("bank-details", service.getBankDetails(id, u) != null ? "complete" : "not-started");
		var family = service.getFamilyDetails(id, u);
		sectionStatus.put("family-details",
				hasText(family.getFatherName()) || hasText(family.getMotherName()) || hasText(family.getSpouseName())
                || (family.getSons() != null && !family.getSons().isEmpty())
                || (family.getDaughters() != null && !family.getDaughters().isEmpty())
						? "complete"
						: "not-started");
		sectionStatus.put("documents", !documentRows.isEmpty() ? "complete" : "not-started");
		sectionStatus.put("retirement", p.getRetirementDate() != null ? "complete" : "not-started");
		int completed = (int) sectionStatus.values().stream().filter("complete"::equals).count();

		m.addAttribute("sectionStatus", sectionStatus);
		m.addAttribute("profileCompletion", Math.round(completed * 100f / sectionStatus.size()));
		m.addAttribute("hasProfilePhoto", hasText(p.getPhotoStorageKey()));
		m.addAttribute("maxProfilePhotoSize", maxProfilePhotoSize);
		m.addAttribute("profileSteps", java.util.List.of(java.util.Map.entry("personal", "Personal Information"),
				java.util.Map.entry("address-emergency", "Address & Emergency Contact"),
				java.util.Map.entry("identity", "Identity Information"),
				java.util.Map.entry("posting", "Present Posting"),
				java.util.Map.entry("service-history", "Transfer History"), java.util.Map.entry("salary", "Salary"),
				java.util.Map.entry("qualifications", "Qualification"),
				java.util.Map.entry("training-skills", "Training & Skills"),
				java.util.Map.entry("bank-details", "Bank Details"),
				java.util.Map.entry("family-details", "Family Details"), java.util.Map.entry("documents", "Documents"),
				java.util.Map.entry("retirement", "Retirement"), java.util.Map.entry("review", "Review")));
	}

	private void addLocationOptions(Model m, String selectedState, String selectedDistrict) {
		java.util.List<String> states;
		java.util.List<String> districts;

		try {
			states = new java.util.ArrayList<>(service.getAllActiveStates());
			districts = new java.util.ArrayList<>(service.getAllActiveDistricts());
		} catch (Exception ex) {
			log.warn(
					"Unable to load State/District master data for Personal Information. Falling back to existing UI lists.",
					ex);
			states = new java.util.ArrayList<>(java.util.List.of("Andhra Pradesh", "Arunachal Pradesh", "Assam",
					"Bihar", "Chhattisgarh", "Goa", "Gujarat", "Haryana", "Himachal Pradesh", "Jharkhand", "Karnataka",
					"Kerala", "Madhya Pradesh", "Maharashtra", "Manipur", "Meghalaya", "Mizoram", "Nagaland", "Odisha",
					"Punjab", "Rajasthan", "Sikkim", "Tamil Nadu", "Telangana", "Tripura", "Uttar Pradesh",
					"Uttarakhand", "West Bengal", "Delhi", "Jammu and Kashmir", "Ladakh", "Puducherry", "Chandigarh",
					"Andaman and Nicobar Islands", "Dadra and Nagar Haveli and Daman and Diu", "Lakshadweep"));
			districts = new java.util.ArrayList<>(java.util.List.of("BAJALI", "BAKSA", "BARPETA", "BISWANATH",
					"BONGAIGAON", "CACHAR", "CHARAIDEO", "CHIRANG", "DARRANG", "DHEMAJI", "DHUBRI", "DIBRUGARH",
					"DIMA HASAO", "GOALPARA", "GOLAGHAT", "HAILAKANDI", "HOJAI", "JORHAT", "KAMRUP",
					"KAMRUP METROPOLITAN", "KARBI ANGLONG", "KOKRAJHAR", "LAKHIMPUR", "MAJULI", "MORIGAON", "NAGAON",
					"NALBARI", "SIVASAGAR", "SONITPUR", "SOUTH SALMARA-MANKACHAR", "SRIBHUMI", "TAMULPUR", "TINSUKIA",
					"UDALGURI", "WEST KARBI ANGLONG"));
		}

		// Preserve previously saved values when they are no longer active in the
		// master tables, so back-navigation never makes a selection disappear.
		if (hasText(selectedState) && states.stream().noneMatch(x -> x.equalsIgnoreCase(selectedState))) {
			states.add(selectedState);
		}
		if (hasText(selectedDistrict) && districts.stream().noneMatch(x -> x.equalsIgnoreCase(selectedDistrict))) {
			districts.add(selectedDistrict);
		}

		m.addAttribute("states", states);
		m.addAttribute("districts", districts);
	}

    @SuppressWarnings("unchecked")
    private void addExtraLocationOptions(Model m, String state, String district) {
        java.util.List<String> states = new java.util.ArrayList<>((java.util.Collection<String>) m.getAttribute("states"));
        java.util.List<String> districts = new java.util.ArrayList<>((java.util.Collection<String>) m.getAttribute("districts"));
        if (hasText(state) && !states.contains(state)) states.add(state);
        if (hasText(district) && !districts.contains(district)) districts.add(district);
        m.addAttribute("states", states);
        m.addAttribute("districts", districts);
    }

	private boolean hasText(String value) {
		return value != null && !value.isBlank();
	}

	private EmployeeProfileRequest toRequest(EmployeeProfileResponse p) {
		return EmployeeProfileRequest.builder().fullName(p.getFullName()).dateOfBirth(p.getDateOfBirth())
				.gender(p.getGender()).maritalStatus(p.getMaritalStatus()).pwbd(p.isPwbd()).disabilityType(p.getDisabilityType())
				.disabilityPercentage(p.getDisabilityPercentage()).udidNumber(p.getUdidNumber()).mobileNo(p.getMobileNo()).email(p.getEmail()).fatherName(p.getFatherName())
				.motherName(p.getMotherName()).spouseName(p.getSpouseName()).alternateMobileNo(p.getAlternateMobileNo())
				.personalEmail(p.getPersonalEmail()).officialEmail(p.getOfficialEmail()).casteId(p.getCasteId())
				.designationId(p.getCurrentDesignationId()).officeId(p.getCurrentOfficeId())
				.locationId(p.getCurrentLocationId()).joiningDate(p.getJoiningDate())
				.employeeType(com.gov.ems.common.enums.EmployeeType.PERMANENT).address(p.getAddress())
				.district(p.getDistrict()).state(p.getState()).pinCode(p.getPinCode())
				.emergencyContact(p.getEmergencyContact()).employmentStatus(p.getEmploymentStatus())
				.retirementDate(p.getRetirementDate()).build();
	}

	private EmployeeServiceHistoryRequest currentPosting(Long id, UserPrincipal u) {
		return service.getServiceHistory(id, u).stream().filter(x -> x.getToDate() == null).findFirst()
				.map(x -> EmployeeServiceHistoryRequest.builder()
						.officeTypeCode(x.getOfficeTypeCode())
						.designationId(x.getDesignationId()).officeId(x.getOfficeId()).locationId(x.getLocationId())
						.fromDate(x.getFromDate()).toDate(x.getToDate()).orderNumber(x.getOrderNumber()).orderDate(x.getOrderDate())
						.remarks(x.getRemarks()).build())
				.orElseGet(EmployeeServiceHistoryRequest::new);
	}

	private boolean isEditMode() {
		return uIsAdmin(request) && "true".equalsIgnoreCase(request.getParameter("editMode"));
	}

	private boolean uIsAdmin(HttpServletRequest request) {
		Object principal = request.getUserPrincipal();
		if (!(principal instanceof org.springframework.security.core.Authentication auth))
			return false;
		return auth.getAuthorities().stream().anyMatch(
				a -> "ROLE_MAKER".equals(a.getAuthority()) || "ROLE_SUPER_ADMIN".equals(a.getAuthority()));
	}

	private String editGo(Long id, String step) {
		return "redirect:/employees/" + id + "/profile/" + step + "?editMode=true";
	}

	private String go(Long id, String step) {
		return "redirect:/employees/" + id + "/profile/" + step;
	}

	private String page(String n) {
		return "employee/wizard/" + n;
	}

	private Object userId(UserPrincipal u) {
		return u != null ? u.getId() : "anonymous";
	}
}
