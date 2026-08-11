package com.gov.ems.controller.web;

import com.gov.ems.common.enums.EmployeeType;
import com.gov.ems.common.enums.EmploymentStatus;
import com.gov.ems.common.enums.Gender;
import com.gov.ems.dto.employee.EmployeeProfileRequest;
import com.gov.ems.dto.employee.EmployeeProfileResponse;
import com.gov.ems.security.UserPrincipal;
import com.gov.ems.service.EmployeeProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/employees")
@Slf4j
@RequiredArgsConstructor
public class EmployeeWebController {

    private final EmployeeProfileService profileService;

    @GetMapping
    public String listEmployees(@AuthenticationPrincipal UserPrincipal userPrincipal,
                                @RequestParam(value = "keyword", required = false) String keyword,
                                @RequestParam(value = "page", defaultValue = "0") int page,
                                @RequestParam(value = "size", defaultValue = "10") int size,
                                Model model) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<EmployeeProfileResponse> profilePage = profileService.getEmployeeProfiles(userPrincipal, keyword, pageable);

        model.addAttribute("user", userPrincipal);
        model.addAttribute("profilePage", profilePage);
        model.addAttribute("keyword", keyword != null ? keyword : "");
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", profilePage.getTotalPages());
        return "employee/employee-list";
    }

    @GetMapping("/new")
    public String showCreateForm(@AuthenticationPrincipal UserPrincipal userPrincipal, Model model) {
        if (!model.containsAttribute("employeeForm")) {
            model.addAttribute("employeeForm", new EmployeeProfileRequest());
        }
        populateFormEnums(model);
        model.addAttribute("user", userPrincipal);
        return "employee/employee-form";
    }

    @PostMapping("/new")
    public String createEmployee(@AuthenticationPrincipal UserPrincipal userPrincipal,
                                 @Valid @ModelAttribute("employeeForm") EmployeeProfileRequest request,
                                 BindingResult bindingResult,
                                 Model model,
                                 RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            populateFormEnums(model);
            model.addAttribute("user", userPrincipal);
            return "employee/employee-form";
        }

        try {
            EmployeeProfileResponse response = profileService.createEmployeeProfile(request, userPrincipal);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Employee Profile created successfully! Employee Code: " + response.getEmployeeCode());
            return "redirect:/employees";
        } catch (Exception ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            populateFormEnums(model);
            model.addAttribute("user", userPrincipal);
            return "employee/employee-form";
        }
    }

    @GetMapping("/{id}")
    public String viewEmployee(@PathVariable Long id,
                               @AuthenticationPrincipal UserPrincipal userPrincipal,
                               Model model) {
        EmployeeProfileResponse profile = profileService.getEmployeeProfileById(id, userPrincipal);
        model.addAttribute("user", userPrincipal);
        model.addAttribute("employee", profile);
        return "employee/employee-view";
    }

    @GetMapping("/{id}/edit")
    public String showEditForm(@PathVariable Long id,
                               @AuthenticationPrincipal UserPrincipal userPrincipal,
                               Model model) {
        EmployeeProfileResponse profile = profileService.getEmployeeProfileById(id, userPrincipal);

        EmployeeProfileRequest form = EmployeeProfileRequest.builder()
                .fullName(profile.getFullName())
                .dateOfBirth(profile.getDateOfBirth())
                .gender(profile.getGender())
                .mobileNo(profile.getMobileNo())
                .email(profile.getEmail())
                .designation(profile.getDesignation())
                .joiningDate(profile.getJoiningDate())
                .employeeType(profile.getEmployeeType())
                .address(profile.getAddress())
                .district(profile.getDistrict())
                .state(profile.getState())
                .pinCode(profile.getPinCode())
                .emergencyContact(profile.getEmergencyContact())
                .employmentStatus(profile.getEmploymentStatus())
                .build();

        model.addAttribute("user", userPrincipal);
        model.addAttribute("employeeId", id);
        model.addAttribute("employeeCode", profile.getEmployeeCode());
        model.addAttribute("employeeForm", form);
        populateFormEnums(model);
        return "employee/employee-edit";
    }

    @PostMapping("/{id}/edit")
    public String updateEmployee(@PathVariable Long id,
                                 @AuthenticationPrincipal UserPrincipal userPrincipal,
                                 @Valid @ModelAttribute("employeeForm") EmployeeProfileRequest request,
                                 BindingResult bindingResult,
                                 Model model,
                                 RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("user", userPrincipal);
            model.addAttribute("employeeId", id);
            populateFormEnums(model);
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
            populateFormEnums(model);
            return "employee/employee-edit";
        }
    }

    @PostMapping("/{id}/delete")
    public String deleteEmployee(@PathVariable Long id,
                                 @AuthenticationPrincipal UserPrincipal userPrincipal,
                                 RedirectAttributes redirectAttributes) {
        try {
            profileService.deleteEmployeeProfile(id, userPrincipal);
            redirectAttributes.addFlashAttribute("successMessage", "Employee Profile deleted successfully!");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/employees";
    }

    private void populateFormEnums(Model model) {
        model.addAttribute("genders", Gender.values());
        model.addAttribute("employeeTypes", EmployeeType.values());
        model.addAttribute("employmentStatuses", EmploymentStatus.values());
    }
}
