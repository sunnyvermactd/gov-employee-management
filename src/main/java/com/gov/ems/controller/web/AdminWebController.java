package com.gov.ems.controller.web;

import com.gov.ems.common.enums.ApprovalStatus;
import com.gov.ems.dto.admin.ApprovalDecisionRequest;
import com.gov.ems.dto.admin.UserApprovalDto;
import com.gov.ems.security.UserPrincipal;
import com.gov.ems.service.AdminService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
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
            redirectAttributes.addFlashAttribute("successMessage", "Signup approved successfully!");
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
            redirectAttributes.addFlashAttribute("successMessage", "Signup request rejected.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/approvals";
    }


    @PostMapping("/approvals/{id}/approve-without-otp")
    public String approveWithoutOtp(@PathVariable Long id,
                                    @AuthenticationPrincipal UserPrincipal userPrincipal,
                                    RedirectAttributes redirectAttributes) {
        try {
            adminService.approveWithoutOtp(id, userPrincipal.getEmail());
            redirectAttributes.addFlashAttribute("successMessage", "Registration approved without signup OTP verification (Super Admin override).");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/approvals";
    }

    @PostMapping("/approvals/{id}/delete")
    public String deleteApproval(@PathVariable Long id,
                                 @AuthenticationPrincipal UserPrincipal userPrincipal,
                                 RedirectAttributes redirectAttributes) {
        try {
            adminService.deleteApproval(id, userPrincipal.getEmail());
            redirectAttributes.addFlashAttribute("successMessage", "Approval request deleted successfully.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/approvals";
    }
}
