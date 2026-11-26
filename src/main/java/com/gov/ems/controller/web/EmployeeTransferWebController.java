package com.gov.ems.controller.web;

import java.io.IOException;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.dto.employee.EmployeeTransferRequest;
import com.gov.ems.master.repository.AccountTypeMasterRepository;
import com.gov.ems.master.repository.OfficeMasterRepository;
import com.gov.ems.master.repository.OfficeTypeMasterRepository;
import com.gov.ems.security.UserPrincipal;
import com.gov.ems.service.EmployeeTransferService;

import lombok.RequiredArgsConstructor;

@Controller
@RequestMapping("/transfers")
@RequiredArgsConstructor
public class EmployeeTransferWebController {
	private final EmployeeTransferService service;
	private final AccountTypeMasterRepository accountTypes;
	private final OfficeTypeMasterRepository officeTypes;
	private final OfficeMasterRepository offices;

	@GetMapping
	@PreAuthorize("hasAnyRole('OFFICE_ADMIN_CREATER','OFFICE_ADMIN_APPROVER','DEPARTMENT_ADMIN','SUPER_ADMIN')")
	public String index(@AuthenticationPrincipal UserPrincipal user, @RequestParam(required = false) String keyword,
			Model model) {
		boolean superAdmin = RoleCode.SUPER_ADMIN.name().equals(user.getRoleCode());
		boolean creator = RoleCode.OFFICE_ADMIN_CREATER.name().equals(user.getRoleCode()) || superAdmin;
		boolean approver = RoleCode.OFFICE_ADMIN_APPROVER.name().equals(user.getRoleCode()) || superAdmin;
		boolean departmentViewer = RoleCode.DEPARTMENT_ADMIN.name().equals(user.getRoleCode());

		// Always initialise collections used by Thymeleaf. This prevents
		// #lists.size(...) / #lists.isEmpty(...) from failing for role-specific views.
		model.addAttribute("employees", java.util.Collections.emptyList());
        model.addAttribute("approvedEmployeeIds", java.util.Collections.emptySet());
        model.addAttribute("pendingEmployeeIds", java.util.Collections.emptySet());
		model.addAttribute("accountTypes", java.util.Collections.emptyList());
		model.addAttribute("officeTypes", java.util.Collections.emptyList());
		model.addAttribute("offices", java.util.Collections.emptyList());
		model.addAttribute("pendingTransfers", java.util.Collections.emptyList());
		model.addAttribute("transferHistory", java.util.Collections.emptyList());
		model.addAttribute("completedLast30Days", java.util.Collections.emptyList());
		model.addAttribute("departmentViewer", false);

		model.addAttribute("user", user);
		model.addAttribute("keyword", keyword == null ? "" : keyword.trim());
		model.addAttribute("creator", creator);
		model.addAttribute("approver", approver);
		model.addAttribute("departmentViewer", departmentViewer);

		if (creator) {
            var candidates = service.searchCandidates(keyword, user);
            model.addAttribute("employees", candidates);
            model.addAttribute("approvedEmployeeIds", service.approvedEmployeeIds(candidates));
            model.addAttribute("pendingEmployeeIds", service.pendingEmployeeIds(candidates));
			model.addAttribute("accountTypes", accountTypes.findByActiveTrueOrderByDisplayOrderAscNameAsc());
			model.addAttribute("officeTypes", officeTypes.findByActiveTrueOrderByDisplayOrderAscNameAsc());
			model.addAttribute("offices", offices.findByActiveTrueOrderByDisplayOrderAscOfficeNameAsc());
		}

		if (approver) {
			model.addAttribute("pendingTransfers", service.pending(user));
			model.addAttribute("transferHistory", service.recentHistory(user));
		} else if (creator) {
			model.addAttribute("transferHistory", service.recentHistory(user));
		}
        if (superAdmin) {
            model.addAttribute("completedLast30Days", service.completedLast30Days(user));
        }
        java.util.List<com.gov.ems.entity.EmployeeTransfer> forRemarks = new java.util.ArrayList<>();
        if (creator || approver) {
            forRemarks.addAll(service.recentHistory(user));
            if (approver) forRemarks.addAll(service.pending(user));
        }
        model.addAttribute("remarkHistory", service.remarkTimeline(forRemarks, user));
		if (departmentViewer) {
			model.addAttribute("pendingTransfers", service.departmentAdminPending(user));
			model.addAttribute("completedLast30Days", service.completedLast30Days(user));
		}

		return "transfer/transfer";
	}

	@PostMapping("/{employeeId}")
	@PreAuthorize("hasAnyRole('OFFICE_ADMIN_CREATER','SUPER_ADMIN')")
	public String submit(@PathVariable Long employeeId,
            @RequestParam String officeTypeCode, @RequestParam Long officeId,
            @RequestParam String sanctionNumber,
            @RequestParam(required = false) String remarks,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestPart(value = "transferOrder", required = false) MultipartFile transferOrder,
            @RequestPart(value = "movementOrder", required = false) MultipartFile movementOrder,
            @RequestPart(value = "releaseOrder", required = false) MultipartFile releaseOrder,
            @RequestPart(value = "joiningLetter", required = false) MultipartFile joiningLetter,
			@AuthenticationPrincipal UserPrincipal user, RedirectAttributes ra) {
		try {
            service.createTransfer(employeeId, EmployeeTransferRequest.builder().officeTypeCode(officeTypeCode).officeId(officeId)
                    .sanctionNumber(sanctionNumber)
                    .remarks(remarks).fromDate(fromDate)
                    .transferOrder(transferOrder).movementOrder(movementOrder)
                    .releaseOrder(releaseOrder).joiningLetter(joiningLetter).build(),
					user);
			ra.addFlashAttribute("successMessage", "Transfer request submitted successfully and is pending approval.");
		} catch (Exception e) {
			ra.addFlashAttribute("errorMessage", e.getMessage());
		}
		return "redirect:/transfers";
	}

	@PostMapping("/{id}/decision")
	@PreAuthorize("hasAnyRole('OFFICE_ADMIN_APPROVER','SUPER_ADMIN')")
	public String decision(@PathVariable Long id, @RequestParam String decision,
			@RequestParam(required = false) String remarks,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @AuthenticationPrincipal UserPrincipal user,
			RedirectAttributes ra) {
		try {
			String status = service.decide(id, decision, remarks, fromDate, user);
			ra.addFlashAttribute("successMessage", "REVERTED".equals(status)
					? "Transfer request reverted successfully and removed from Pending Transfer Approvals."
					: "Transfer request approved successfully.");
		} catch (Exception e) {
			ra.addFlashAttribute("errorMessage", e.getMessage());
		}
		return "redirect:/transfers";
	}

    @GetMapping("/{id}/attachments/{documentType}")
    @PreAuthorize("hasAnyRole('DEPARTMENT_ADMIN','OFFICE_ADMIN_CREATER','OFFICE_ADMIN_APPROVER','SUPER_ADMIN')")
    public ResponseEntity<InputStreamResource> typedAttachment(@PathVariable Long id,
            @PathVariable String documentType, @AuthenticationPrincipal UserPrincipal user) throws IOException {
        Path path = service.attachmentPath(id, documentType, user);
        String ct = Files.probeContentType(path);
        MediaType mt;
        try { mt = ct == null ? MediaType.APPLICATION_OCTET_STREAM : MediaType.parseMediaType(ct); }
        catch (Exception ex) { mt = MediaType.APPLICATION_OCTET_STREAM; }
        return ResponseEntity.ok().contentType(mt)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + path.getFileName() + "\"")
                .body(new InputStreamResource(Files.newInputStream(path)));
    }

	@GetMapping("/{id}/attachment")
	@PreAuthorize("hasAnyRole('DEPARTMENT_ADMIN','OFFICE_ADMIN_CREATER','OFFICE_ADMIN_APPROVER','SUPER_ADMIN')")
	public ResponseEntity<InputStreamResource> attachment(@PathVariable Long id,
			@AuthenticationPrincipal UserPrincipal user) throws IOException {
		Path path = service.attachmentPath(id, user);
		String ct = Files.probeContentType(path);
		MediaType mt;
		try {
			mt = ct == null ? MediaType.APPLICATION_OCTET_STREAM : MediaType.parseMediaType(ct);
		} catch (Exception e) {
			mt = MediaType.APPLICATION_OCTET_STREAM;
		}
		return ResponseEntity.ok().contentType(mt)
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + path.getFileName() + "\"")
				.body(new InputStreamResource(Files.newInputStream(path)));
	}
}