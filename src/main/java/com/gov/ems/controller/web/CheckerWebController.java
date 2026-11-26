package com.gov.ems.controller.web;

import com.gov.ems.common.enums.ApprovalStatus;
import com.gov.ems.entity.EmployeeChangeRequest;
import com.gov.ems.repository.EmployeeProfileApprovalRepository;
import com.gov.ems.repository.EmployeeProfileRepository;
import com.gov.ems.security.UserPrincipal;
import com.gov.ems.service.EmployeeChangeRequestService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.util.*;

@Controller
@RequestMapping("/OFFICE_ADMIN_APPROVER")
@PreAuthorize("hasAnyRole('OFFICE_ADMIN_APPROVER','SUPER_ADMIN')")
@RequiredArgsConstructor
public class CheckerWebController {
	private final EmployeeChangeRequestService service;
	private final EmployeeProfileApprovalRepository approvalRepo;
	private final EmployeeProfileRepository employeeRepo;

	@GetMapping("/requests")
	public String requests(@AuthenticationPrincipal UserPrincipal u, Model m) {
		m.addAttribute("requests", service.allRequests(u));
		if (com.gov.ems.common.enums.RoleCode.SUPER_ADMIN.name().equals(u.getRoleCode()))
			m.addAttribute("createApprovals", approvalRepo.findAllByOrderByCreatedAtDesc());
		else {
			m.addAttribute("createApprovals", approvalRepo.findAllByOrderByCreatedAtDesc().stream()
					.filter(a -> a.getEmployeeProfile().getOfficeType() != null
							&& a.getEmployeeProfile().getOfficeName() != null
							&& a.getEmployeeProfile().getOfficeType().equalsIgnoreCase(u.getOfficeType())
							&& a.getEmployeeProfile().getOfficeName().equalsIgnoreCase(u.getOfficeName()))
					.toList());
		}
		return "OFFICE_ADMIN_APPROVER/requests";
	}

	@PostMapping("/requests/{id}/decision")
	public String decision(@PathVariable Long id, @RequestParam String decision,
			@RequestParam(required = false) String remarks, @AuthenticationPrincipal UserPrincipal u,
			RedirectAttributes ra) {
		try {
			service.decide(id, decision, remarks, u);
			ra.addFlashAttribute("successMessage", "OFFICE_ADMIN_APPROVER decision saved.");
		} catch (Exception e) {
			ra.addFlashAttribute("errorMessage", e.getMessage());
		}
		return "redirect:/OFFICE_ADMIN_APPROVER/requests";
	}

	@PostMapping("/create/{employeeId}/decision")
	public String createDecision(@PathVariable Long employeeId, @RequestParam String decision,
			@RequestParam(required = false) String remarks, @AuthenticationPrincipal UserPrincipal u,
			RedirectAttributes ra) {
		try {
			service.decideCreate(employeeId, decision, remarks, u);
			ra.addFlashAttribute("successMessage", "Employee creation decision saved.");
		} catch (Exception e) {
			ra.addFlashAttribute("errorMessage", e.getMessage());
		}
		return "redirect:/OFFICE_ADMIN_APPROVER/requests";
	}
}
