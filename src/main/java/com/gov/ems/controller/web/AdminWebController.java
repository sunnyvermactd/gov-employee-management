package com.gov.ems.controller.web;

import com.gov.ems.common.enums.ApprovalStatus;
import com.gov.ems.dto.admin.ApprovalDecisionRequest;
import com.gov.ems.dto.admin.DepartmentDto;
import com.gov.ems.dto.admin.UserApprovalDto;
import com.gov.ems.security.UserPrincipal;
import com.gov.ems.service.AdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/admin")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@Slf4j
@RequiredArgsConstructor
public class AdminWebController {

    private final AdminService adminService;

    @GetMapping("/approvals")
    public String listApprovals(@AuthenticationPrincipal UserPrincipal userPrincipal, Model model) {
        List<UserApprovalDto> approvals = adminService.getAllApprovals();
        model.addAttribute("user", userPrincipal);
        model.addAttribute("approvals", approvals);
        return "admin/approval-list";
    }

    @GetMapping("/approvals/{id}")
    public String viewApproval(@PathVariable Long id,
                               @AuthenticationPrincipal UserPrincipal userPrincipal,
                               Model model) {
        UserApprovalDto approval = adminService.getApprovalById(id);
        model.addAttribute("user", userPrincipal);
        model.addAttribute("approval", approval);
        return "admin/approval-view";
    }

    @PostMapping("/approvals/{id}/approve")
    public String approveUser(@PathVariable Long id,
                              @RequestParam(value = "remarks", required = false) String remarks,
                              @AuthenticationPrincipal UserPrincipal userPrincipal,
                              RedirectAttributes redirectAttributes) {
        try {
            ApprovalDecisionRequest request = new ApprovalDecisionRequest(ApprovalStatus.APPROVED, remarks);
            adminService.decideUserApproval(id, request, userPrincipal.getEmail());
            redirectAttributes.addFlashAttribute("successMessage", "Department Admin signup approved successfully!");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/approvals";
    }

    @PostMapping("/approvals/{id}/reject")
    public String rejectUser(@PathVariable Long id,
                             @RequestParam(value = "remarks", required = false) String remarks,
                             @AuthenticationPrincipal UserPrincipal userPrincipal,
                             RedirectAttributes redirectAttributes) {
        try {
            ApprovalDecisionRequest request = new ApprovalDecisionRequest(ApprovalStatus.REJECTED, remarks);
            adminService.decideUserApproval(id, request, userPrincipal.getEmail());
            redirectAttributes.addFlashAttribute("successMessage", "Department Admin signup request rejected.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/approvals";
    }

    @GetMapping("/departments")
    public String listDepartments(@AuthenticationPrincipal UserPrincipal userPrincipal, Model model) {
        if (!model.containsAttribute("departmentForm")) {
            model.addAttribute("departmentForm", new DepartmentDto());
        }
        model.addAttribute("user", userPrincipal);
        model.addAttribute("departments", adminService.getAllDepartments());
        return "admin/department-list";
    }

    @PostMapping("/departments")
    public String createDepartment(@AuthenticationPrincipal UserPrincipal userPrincipal,
                                   @Valid @ModelAttribute("departmentForm") DepartmentDto dto,
                                   BindingResult bindingResult,
                                   Model model,
                                   RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("user", userPrincipal);
            model.addAttribute("departments", adminService.getAllDepartments());
            return "admin/department-list";
        }

        try {
            adminService.createDepartment(dto, userPrincipal.getEmail());
            redirectAttributes.addFlashAttribute("successMessage", "New department created successfully!");
            return "redirect:/admin/departments";
        } catch (Exception ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            model.addAttribute("user", userPrincipal);
            model.addAttribute("departments", adminService.getAllDepartments());
            return "admin/department-list";
        }
    }
}
