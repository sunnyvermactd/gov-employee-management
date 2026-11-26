package com.gov.ems.controller.web;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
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
import java.time.LocalDate;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.gov.ems.common.enums.EmploymentStatus;
import com.gov.ems.common.enums.Gender;
import com.gov.ems.dto.employee.EmployeeProfileRequest;
import com.gov.ems.dto.employee.EmployeeProfileResponse;
import com.gov.ems.repository.CasteRepository;
import com.gov.ems.repository.DesignationRepository;
import com.gov.ems.repository.DistrictRepository;
import com.gov.ems.repository.LocationRepository;
import com.gov.ems.master.repository.OfficeMasterRepository;
import com.gov.ems.master.repository.DepartmentDesignationRepository;
import com.gov.ems.repository.StateRepository;
import com.gov.ems.security.UserPrincipal;
import com.gov.ems.service.EmployeeProfileService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequestMapping("/employees")
@Slf4j
@RequiredArgsConstructor
public class EmployeeWebController {

	private final EmployeeProfileService profileService;
	private final DesignationRepository designationRepository;
	private final CasteRepository casteRepository;
	private final OfficeMasterRepository officeRepository;
	private final DepartmentDesignationRepository departmentDesignationRepository;
	private final LocationRepository locationRepository;
	private final StateRepository stateRepository;
	private final DistrictRepository districtRepository;

	@GetMapping
	public String listEmployees(@AuthenticationPrincipal UserPrincipal userPrincipal,
			@RequestParam(value = "keyword", required = false) String keyword,
			@RequestParam(value = "officeType", required = false) String officeType,
			@RequestParam(value = "officeName", required = false) String officeName,
			@RequestParam(value = "retirementFrom", required = false) LocalDate retirementFrom,
			@RequestParam(value = "retirementTo", required = false) LocalDate retirementTo,
			@RequestParam(value = "status", required = false) String status,
			@RequestParam(value = "designation", required = false) String designation,
			@RequestParam(value = "page", defaultValue = "0") int page,
			@RequestParam(value = "size", defaultValue = "20") int size,
			@RequestParam(value = "sortBy", defaultValue = "retirementDate") String sortBy,
			@RequestParam(value = "direction", defaultValue = "asc") String direction, Model model) {
		if (userPrincipal != null && "EMPLOYEE".equals(userPrincipal.getRoleCode())) {
			String code = userPrincipal.getEmployeeCode();
			if (code != null)
				return profileService.findProfileIdByEmployeeCode(code).map(id -> "redirect:/employees/" + id)
						.orElse("redirect:/signin?error=Employee+profile+not+linked");
			return "redirect:/signin?error=Employee+profile+not+linked";
		}
		String safeSort = java.util.Set.of("employeeCode", "fullName", "designation", "officeName", "retirementDate",
				"joiningDate", "createdAt").contains(sortBy) ? sortBy : "retirementDate";
		Sort.Direction sortDirection = "desc".equalsIgnoreCase(direction) ? Sort.Direction.DESC : Sort.Direction.ASC;
		Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100),
				Sort.by(new Sort.Order(sortDirection, safeSort).nullsLast(), Sort.Order.asc("employeeCode")));
		Page<EmployeeProfileResponse> profilePage = profileService.getEmployeeProfilesFiltered(userPrincipal, keyword,
				officeType, officeName, retirementFrom, retirementTo, status, designation, pageable);
		model.addAttribute("user", userPrincipal);
		model.addAttribute("profilePage", profilePage);
		model.addAttribute("keyword", keyword != null ? keyword : "");
		model.addAttribute("officeType", officeType != null ? officeType : "");
		model.addAttribute("officeName", officeName != null ? officeName : "");
		model.addAttribute("retirementFrom", retirementFrom);
		model.addAttribute("retirementTo", retirementTo);
		model.addAttribute("status", status != null ? status : "");
		model.addAttribute("designation", designation != null ? designation : "");
		model.addAttribute("sortBy", sortBy);
		model.addAttribute("direction", direction);
		model.addAttribute("officeTypes", officeRepository.findByActiveTrueOrderByOfficeNameAsc().stream()
				.map(o -> o.getOfficeType()).distinct().toList());
		model.addAttribute("offices", officeRepository.findByActiveTrueOrderByOfficeNameAsc());
		model.addAttribute("designations", designationRepository.findByActiveTrueOrderByDisplayOrderAscNameAsc());
		model.addAttribute("employmentStatuses", EmploymentStatus.values());
		model.addAttribute("currentPage", page);
		model.addAttribute("totalPages", profilePage.getTotalPages());
		return "employee/employee-list";
	}

	@GetMapping("/new")
	@org.springframework.security.access.prepost.PreAuthorize("hasRole('OFFICE_ADMIN_CREATER')")
	public String showCreateForm(@AuthenticationPrincipal UserPrincipal userPrincipal, Model model) {
		if (!model.containsAttribute("employeeForm")) {
			EmployeeProfileRequest form = new EmployeeProfileRequest();
			// Repeatable sections are maintained through their dedicated profile modules.
			model.addAttribute("employeeForm", form);
		}
		populateFormEnums(model, userPrincipal);
		populateLocationOptions(model);
		model.addAttribute("user", userPrincipal);
		return "employee/employee-form";
	}

	@PostMapping("/new")
	@org.springframework.security.access.prepost.PreAuthorize("hasRole('OFFICE_ADMIN_CREATER')")
	public String createEmployee(@AuthenticationPrincipal UserPrincipal userPrincipal,
			@Valid @ModelAttribute("employeeForm") EmployeeProfileRequest request, BindingResult bindingResult,
			@RequestPart(value = "photo", required = false) MultipartFile photo, Model model,
			RedirectAttributes redirectAttributes) {
		if (bindingResult.hasErrors()) {
			populateFormEnums(model, userPrincipal);
			populateLocationOptions(model);
			model.addAttribute("user", userPrincipal);
			return "employee/employee-form";
		}

		try {
			EmployeeProfileResponse response = profileService.createEmployeeProfileDraft(request, userPrincipal);
			if (photo != null && !photo.isEmpty()) {
				profileService.uploadProfilePhoto(response.getId(), photo, userPrincipal);
			}
			String loginMessage;
			try {
				String temporaryPassword = profileService.createOrResetEmployeeLogin(response.getId(), userPrincipal);
				loginMessage = " Employee login created: " + response.getEmail() + " | Temporary password: "
						+ temporaryPassword + ". Ask the employee to change it after first login.";
			} catch (Exception loginEx) {
				loginMessage = " Employee login was not created automatically: " + loginEx.getMessage()
						+ " Use Create/Reset Login after completing email and mobile details.";
			}
			redirectAttributes.addFlashAttribute("successMessage",
					"Employee Profile created successfully. Continue with Address & Emergency Contact." + loginMessage);
			return "redirect:/employees/" + response.getId() + "/profile/address-emergency";
		} catch (Exception ex) {
			model.addAttribute("errorMessage", ex.getMessage());
			populateFormEnums(model, userPrincipal);
			model.addAttribute("user", userPrincipal);
			return "employee/employee-form";
		}
	}

	@GetMapping("/{id}")
	public String viewEmployee(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal userPrincipal,
			Model model) {
		EmployeeProfileResponse profile = profileService.getEmployeeProfileById(id, userPrincipal);
		model.addAttribute("user", userPrincipal);
		model.addAttribute("employee", profile);
		// Load the complete employee service/profile sections for the profile page.
		model.addAttribute("serviceHistory", profileService.getServiceHistory(id, userPrincipal));
		model.addAttribute("salaryHistory", profileService.getSalaryHistory(id, userPrincipal));
		model.addAttribute("qualifications", profileService.getQualifications(id, userPrincipal));
		model.addAttribute("trainings", profileService.getTrainings(id, userPrincipal));
		model.addAttribute("skills", profileService.getSkills(id, userPrincipal));
		model.addAttribute("documents", profileService.getDocuments(id, userPrincipal));
		model.addAttribute("bankDetails", profileService.getBankDetails(id, userPrincipal));
		model.addAttribute("familyDetails", profileService.getFamilyDetails(id, userPrincipal));
		return "employee/employee-view";
	}

	@GetMapping("/{id}/edit")
	public String showEditForm(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal userPrincipal) {
		// Editing is handled by the complete 14-step Employee Profile Wizard.
		// Do not open the legacy three-section editor.
		profileService.getEmployeeProfileById(id, userPrincipal);
		return "redirect:/employees/" + id + "/profile/personal";
	}

	@PostMapping("/{id}/edit")
	public String updateEmployee(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal userPrincipal,
			@Valid @ModelAttribute("employeeForm") EmployeeProfileRequest request, BindingResult bindingResult,
			@RequestPart(value = "photo", required = false) MultipartFile photo, Model model,
			RedirectAttributes redirectAttributes) {
		if (bindingResult.hasErrors()) {
			model.addAttribute("user", userPrincipal);
			model.addAttribute("employeeId", id);
			populateFormEnums(model, userPrincipal);
			return "employee/employee-edit";
		}

		try {
			profileService.updateEmployeeProfile(id, request, userPrincipal);
			redirectAttributes.addFlashAttribute("successMessage", "Employee Profile updated successfully!");
			return "redirect:/employees/" + id;
		} catch (Exception ex) {
			model.addAttribute("errorMessage", ex.getMessage());
			model.addAttribute("user", userPrincipal);
			model.addAttribute("employeeId", id);
			populateFormEnums(model, userPrincipal);
			return "employee/employee-edit";
		}
	}

	@PostMapping("/{id}/login")
	public String createEmployeeLogin(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal user,
			RedirectAttributes ra) {
		try {
			String password = profileService.createOrResetEmployeeLogin(id, user);
			ra.addFlashAttribute("successMessage",
					"Employee login created/reset. Login email: "
							+ profileService.getEmployeeProfileById(id, user).getEmail() + " | Temporary password: "
							+ password);
		} catch (Exception ex) {
			ra.addFlashAttribute("errorMessage", ex.getMessage());
		}
		return "redirect:/employees/" + id;
	}

	@PostMapping("/{id}/delete")
	public String deleteEmployee(@PathVariable Long id, @AuthenticationPrincipal UserPrincipal userPrincipal,
			RedirectAttributes redirectAttributes) {
		try {
			profileService.deleteEmployeeProfile(id, userPrincipal);
			redirectAttributes.addFlashAttribute("successMessage", "Employee Profile deleted successfully!");
		} catch (Exception ex) {
			redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
		}
		return "redirect:/employees";
	}

	private void populateFormEnums(Model model, UserPrincipal userPrincipal) {
		model.addAttribute("genders", Gender.values());
		model.addAttribute("employmentStatuses", EmploymentStatus.values());
		model.addAttribute("designations", designationRepository.findByActiveTrueOrderByDisplayOrderAscNameAsc());
		model.addAttribute("departmentDesignations",
				"SUPER_ADMIN".equals(userPrincipal.getRoleCode())
						? departmentDesignationRepository.findByActiveTrueOrderByDisplayOrderAscNameAsc()
						: java.util.List.of());
		model.addAttribute("castes", casteRepository.findByActiveTrueOrderByDisplayOrderAscNameAsc());
		model.addAttribute("offices",
				officeRepository.findByActiveTrueOrderByOfficeNameAsc().stream()
						.filter(o -> "SUPER_ADMIN".equals(userPrincipal.getRoleCode()) || (o.getOfficeType() != null
								&& o.getOfficeType().getCode().equalsIgnoreCase(userPrincipal.getOfficeType())
								&& o.getOfficeName().equalsIgnoreCase(userPrincipal.getOfficeName())))
						.toList());
		model.addAttribute("locations", locationRepository.findByActiveTrueOrderByLocationNameAsc());
	}

//	private void populateLocationOptions(Model model) {
//		model.addAttribute("states",
//				java.util.List.of("Andhra Pradesh", "Arunachal Pradesh", "Assam", "Bihar", "Chhattisgarh", "Goa",
//						"Gujarat", "Haryana", "Himachal Pradesh", "Jharkhand", "Karnataka", "Kerala", "Madhya Pradesh",
//						"Maharashtra", "Manipur", "Meghalaya", "Mizoram", "Nagaland", "Odisha", "Punjab", "Rajasthan",
//						"Sikkim", "Tamil Nadu", "Telangana", "Tripura", "Uttar Pradesh", "Uttarakhand", "West Bengal",
//						"Delhi", "Jammu and Kashmir", "Ladakh", "Puducherry", "Chandigarh",
//						"Andaman and Nicobar Islands", "Dadra and Nagar Haveli and Daman and Diu", "Lakshadweep"));
//		model.addAttribute("districts", java.util.List.of("BAJALI", "BAKSA", "BARPETA", "BISWANATH", "BONGAIGAON",
//				"CACHAR", "CHARAIDEO", "CHIRANG", "DARRANG", "DHEMAJI", "DHUBRI", "DIBRUGARH", "DIMA HASAO", "GOALPARA",
//				"GOLAGHAT", "HAILAKANDI", "HOJAI", "JORHAT", "KAMRUP", "KAMRUP METROPOLITAN", "KARBI ANGLONG",
//				"KOKRAJHAR", "LAKHIMPUR", "MAJULI", "MORIGAON", "NAGAON", "NALBARI", "SIVASAGAR", "SONITPUR",
//				"SOUTH SALMARA-MANKACHAR", "SRIBHUMI", "TAMULPUR", "TINSUKIA", "UDALGURI", "WEST KARBI ANGLONG"));
//	}

	private void populateLocationOptions(Model model) {
		// Both dropdowns are populated independently directly from database entities
		// Model receives simple List<String> objects directly
		model.addAttribute("states", stateRepository.findActiveStateNames());
		model.addAttribute("districts", districtRepository.findActiveDistrictNames());
	}

}
