package com.gov.ems.service;

import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.dto.employee.EmployeeTransferRequest;
import com.gov.ems.entity.AppUser;
import com.gov.ems.entity.EmployeeProfile;
import com.gov.ems.entity.EmployeeServiceHistory;
import com.gov.ems.entity.EmployeeTransfer;
import com.gov.ems.entity.EmployeeTransferAttachment;
import com.gov.ems.entity.Designation;
import com.gov.ems.exception.BusinessValidationException;
import com.gov.ems.exception.ResourceNotFoundException;
import com.gov.ems.exception.UnauthorizedAccessException;
import com.gov.ems.master.entity.AccountTypeMaster;
import com.gov.ems.master.entity.OfficeMaster;
import com.gov.ems.master.repository.AccountTypeMasterRepository;
import com.gov.ems.master.repository.OfficeMasterRepository;
import com.gov.ems.repository.AppUserRepository;
import com.gov.ems.repository.EmployeeProfileRepository;
import com.gov.ems.repository.EmployeeServiceHistoryRepository;
import com.gov.ems.repository.EmployeeTransferRepository;
import com.gov.ems.repository.DesignationRepository;
import com.gov.ems.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.util.ArrayList;
import java.util.Map;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class EmployeeTransferService {
	private final EmployeeProfileRepository employeeRepository;
	private final EmployeeTransferRepository transferRepository;
	private final EmployeeServiceHistoryRepository serviceHistoryRepository;
	private final AccountTypeMasterRepository accountTypeRepository;
	private final OfficeMasterRepository officeRepository;
	private final AppUserRepository userRepository;
	private final DesignationRepository designationRepository;
	private final AuditService auditService;

	@org.springframework.beans.factory.annotation.Value("${ems.storage.employee-documents:uploads/employee-documents}")
	private String storageRoot;

	@Transactional(readOnly = true)
	public List<EmployeeProfile> searchCandidates(String keyword, UserPrincipal user) {
		requireCreator(user);
		if (!StringUtils.hasText(keyword)) {
			return List.of();
		}

		/*
		 * Search by employee code or name without applying an office-string equality
		 * filter. The old scope query could hide a valid employee when office values
		 * differed only by case/spacing or when the logged-in user's scope was stored
		 * differently from employee_profile.
		 */
		return employeeRepository.searchTransferCandidatesGlobal(keyword.trim());
	}

    @Transactional(readOnly = true)
    public java.util.Set<Long> pendingEmployeeIds(List<EmployeeProfile> candidates) {
        if (candidates == null || candidates.isEmpty()) return java.util.Set.of();
        List<Long> employeeIds = candidates.stream().map(EmployeeProfile::getId).toList();
        return java.util.Set.copyOf(transferRepository.findPendingEmployeeIds(employeeIds));
    }

    @Transactional(readOnly = true)
    public java.util.Set<Long> approvedEmployeeIds(List<EmployeeProfile> candidates) {
        if (candidates == null || candidates.isEmpty()) return java.util.Set.of();
        List<Long> employeeIds = candidates.stream().map(EmployeeProfile::getId).toList();
        return java.util.Set.copyOf(transferRepository.findApprovedEmployeeIds(employeeIds));
    }

	@Transactional
	public EmployeeTransfer createTransfer(Long employeeId, EmployeeTransferRequest request, UserPrincipal user) {
		requireCreator(user);
		EmployeeProfile employee = employeeRepository.findById(employeeId)
				.orElseThrow(() -> new ResourceNotFoundException("Employee profile not found."));
		if (!RoleCode.SUPER_ADMIN.name().equals(user.getRoleCode()))
			validateScope(employee, user);
		if (transferRepository.existsByEmployeeIdAndStatus(employeeId, "PENDING"))
			throw new BusinessValidationException("A transfer request for this employee is already pending.");

		if (request == null)
            throw new BusinessValidationException("Transfer request is required.");
        // Never trust a client-supplied Account Type; the destination is always Office Admin Approver.
        if (!StringUtils.hasText(request.getSanctionNumber()))
            throw new BusinessValidationException("Sanction Number is required.");
        if (request.getSanctionNumber().trim().length() > 100)
            throw new BusinessValidationException("Sanction Number cannot exceed 100 characters.");
        if (request.getRemarks() != null && request.getRemarks().length() > 1000)
            throw new BusinessValidationException("Remarks cannot exceed 1000 characters.");
        // The submission date follows the Assam business timezone, not the host JVM timezone.
        LocalDate requestedFromDate = request.getFromDate() != null
                ? request.getFromDate() : LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
        validateEffectiveDate(requestedFromDate, employee);
        validateMandatoryDocuments(request);
		if (!StringUtils.hasText(request.getOfficeTypeCode()))
			throw new BusinessValidationException("Office Type is required.");
		if (request.getOfficeId() == null)
			throw new BusinessValidationException("Office is required.");

		AccountTypeMaster accountType = accountTypeRepository
                .findByRoleCodeAndActiveTrue(RoleCode.OFFICE_ADMIN_APPROVER.name())
                .orElseThrow(() -> new BusinessValidationException(
                        "Office Admin Approver Account Type is missing or inactive in Account Type Master."));
		OfficeMaster office = officeRepository.findById(request.getOfficeId())
				.orElseThrow(() -> new ResourceNotFoundException("Office not found."));
		if (!office.isActive())
			throw new BusinessValidationException("Selected Office is inactive.");
		if (office.getOfficeType() == null
				|| !office.getOfficeType().getCode().equalsIgnoreCase(request.getOfficeTypeCode()))
			throw new BusinessValidationException("Selected Office does not belong to the selected Office Type.");
		if (same(employee.getAccountType(), accountType.getCode())
				&& same(employee.getOfficeType(), office.getOfficeType().getCode())
				&& same(employee.getOfficeName(), office.getOfficeName()))
			throw new BusinessValidationException("New posting must be different from the employee's current posting.");

		AppUser maker = userRepository.findById(user.getId())
				.orElseThrow(() -> new ResourceNotFoundException("Current user not found."));
		EmployeeTransfer transfer = EmployeeTransfer.builder().employee(employee)
				.fromAccountType(employee.getAccountType()).fromOfficeType(employee.getOfficeType())
				.fromOfficeName(employee.getOfficeName()).accountType(accountType.getCode())
				.officeType(office.getOfficeType().getCode()).officeName(office.getOfficeName()).office(office)
				.status("PENDING").maker(maker).requestedFromDate(requestedFromDate)
                .sanctionNumber(request.getSanctionNumber().trim())
                .remarks(request.getRemarks() == null ? null : request.getRemarks().trim()).build();
		saveTypedAttachments(transfer, employee, request);
		transfer = transferRepository.save(transfer);
		auditService.logAction("EMPLOYEE_TRANSFER", employee.getId(),
				com.gov.ems.common.enums.AuditAction.EMPLOYEE_UPDATED, user.getEmail(),
				employee.getOfficeType() + " / " + employee.getOfficeName(),
				transfer.getOfficeType() + " / " + transfer.getOfficeName(),
				"Transfer request submitted and pending approval");
		return transfer;
	}

	@Transactional(readOnly = true)
	public List<EmployeeTransfer> pending(UserPrincipal user) {
		requireApprover(user);
		if (RoleCode.SUPER_ADMIN.name().equals(user.getRoleCode()))
			return transferRepository.findLatestByStatus("PENDING");
		requireScope(user);
		String expectedAccountType = accountTypeRepository.findByRoleCodeAndActiveTrue(user.getRoleCode())
				.map(AccountTypeMaster::getCode).orElse(null);
		List<EmployeeTransfer> rows = transferRepository
                .findLatestByStatusAndDestinationOffice("PENDING",
						user.getOfficeType(), user.getOfficeName());
		if (expectedAccountType == null)
			return rows;
		return rows.stream().filter(t -> expectedAccountType.equalsIgnoreCase(t.getAccountType())).toList();
	}

	@Transactional(readOnly = true)
	public List<EmployeeTransfer> history(Long employeeId, UserPrincipal user) {
		EmployeeProfile employee = employeeRepository.findById(employeeId)
				.orElseThrow(() -> new ResourceNotFoundException("Employee profile not found."));
		if (RoleCode.SUPER_ADMIN.name().equals(user.getRoleCode()))
			return transferRepository.findFirstByEmployeeIdOrderByIdDesc(employeeId).map(List::of).orElseGet(List::of);
		if (RoleCode.OFFICE_ADMIN_APPROVER.name().equals(user.getRoleCode()))
			return transferRepository.findFirstByEmployeeIdOrderByIdDesc(employeeId).map(List::of).orElseGet(List::of);
		validateScope(employee, user);
		return transferRepository.findFirstByEmployeeIdOrderByIdDesc(employeeId).map(List::of).orElseGet(List::of);
	}

	@Transactional
	public String decide(Long transferId, String decision, String remarks, UserPrincipal user) {
        return decide(transferId, decision, remarks, null, user);
    }

    @Transactional
    public String decide(Long transferId, String decision, String remarks, LocalDate fromDate, UserPrincipal user) {
		requireApprover(user);
		EmployeeTransfer transfer = transferRepository.findForDecision(transferId)
				.orElseThrow(() -> new ResourceNotFoundException("Transfer request not found."));
		if (!"PENDING".equals(transfer.getStatus()))
			throw new BusinessValidationException("This transfer request has already been decided.");
		if (RoleCode.OFFICE_ADMIN_APPROVER.name().equals(user.getRoleCode())) {
			if (!same(user.getOfficeType(), transfer.getOfficeType())
					|| !same(user.getOfficeName(), transfer.getOfficeName()))
				throw new UnauthorizedAccessException(
						"You can only review transfer requests assigned to your Office Type and Office.");
			String expectedAccountType = accountTypeRepository.findByRoleCodeAndActiveTrue(user.getRoleCode())
					.map(AccountTypeMaster::getCode).orElse(null);
			if (expectedAccountType != null && !expectedAccountType.equalsIgnoreCase(transfer.getAccountType()))
				throw new UnauthorizedAccessException("This transfer belongs to a different Account Type.");
			if (transfer.getMaker() != null && transfer.getMaker().getId().equals(user.getId()))
				throw new UnauthorizedAccessException(
						"Office Admin Creater cannot approve their own transfer request.");
		}
		// Rejecting/deleting transfer requests is no longer permitted. The approver
		// must provide actionable feedback and revert the pending request instead.
		String d = decision == null ? "" : decision.trim().toUpperCase(Locale.ROOT);
		if (!"APPROVED".equals(d) && !"REVERTED".equals(d))
			throw new BusinessValidationException("Decision must be APPROVED or REVERTED.");
		String revertMessage = null;
		if ("REVERTED".equals(d)) {
			if (!StringUtils.hasText(remarks))
				throw new BusinessValidationException("A modification message is required to revert a transfer.");
			revertMessage = remarks.trim();
			if (revertMessage.length() > 1000)
				throw new BusinessValidationException("Modification message must not exceed 1000 characters.");
		}

		AppUser approver = userRepository.findById(user.getId())
				.orElseThrow(() -> new ResourceNotFoundException("Current user not found."));
        if ("APPROVED".equals(d)) {
            if (!StringUtils.hasText(transfer.getSanctionNumber()))
                throw new BusinessValidationException(
                        "Sanction Number is missing. Revert this older request and ask the Creator to resubmit.");
            if (!hasTransferOrder(transfer))
                throw new BusinessValidationException(
                        "Transfer Order copy is missing. Revert this request so the Creator can upload it again.");
            // From Date priority: approver override > creator selection > submission date.
            // The submitted default is stored at creation so an empty approver field
            // cannot accidentally fall back to today's approval date.
            LocalDate effective = fromDate != null ? fromDate : submittedFromDate(transfer);
            validateEffectiveDate(effective, transfer.getEmployee());
            transfer.setApprovedFromDate(effective);
            if (StringUtils.hasText(remarks)) {
				String approvalMessage = remarks.trim();
				if (approvalMessage.length() > 1000)
					throw new BusinessValidationException("Remarks must not exceed 1000 characters.");
	                transfer.setApprovalRemarks(approvalMessage);
			}
			applyApprovedTransfer(transfer, approver);
		} else {
			transfer.setStatus("REVERTED");
			// Preserve the requester's original remarks and uploaded documents.
			transfer.setRevertMessage(revertMessage);
		}
		transfer.setApprover(approver);
		transfer.setDecidedAt(LocalDateTime.now());
		transferRepository.save(transfer);
		auditService.logAction("EMPLOYEE_TRANSFER", transfer.getEmployee().getId(),
				com.gov.ems.common.enums.AuditAction.EMPLOYEE_UPDATED, user.getEmail(), "PENDING",
				"REVERTED".equals(d) ? "REVERTED | " + revertMessage : transfer.getStatus(),
				"Transfer request #" + transfer.getId() +
						("REVERTED".equals(d) ? " reverted for modification" : " approved"));
		return transfer.getStatus();
	}

	@Transactional
	protected void applyApprovedTransfer(EmployeeTransfer transfer, AppUser approver) {
		EmployeeProfile employee = employeeRepository.findById(transfer.getEmployee().getId())
				.orElseThrow(() -> new ResourceNotFoundException("Employee profile not found."));
        LocalDate effective = transfer.getApprovedFromDate() != null
                ? transfer.getApprovedFromDate() : submittedFromDate(transfer);
        validateEffectiveDate(effective, employee);
        EmployeeServiceHistory current = serviceHistoryRepository.findByEmployeeIdAndToDateIsNull(employee.getId())
				.orElse(null);

		if (current != null && current.getFromDate() != null) {
            if (!effective.isAfter(current.getFromDate()))
                throw new BusinessValidationException(
                        "Transfer From Date must be after the current Service History start date ("
                                + current.getFromDate() + "). Choose a later date.");
            current.setToDate(effective.minusDays(1));
			current.setRemarks(appendRemarks(current.getRemarks(),
					"Posting closed due to approved transfer. Transfer ID: " + transfer.getId()));
			serviceHistoryRepository.save(current);
		}

		if (employee.getRetirementDate() != null && effective.isAfter(employee.getRetirementDate()))
			throw new BusinessValidationException("Transfer effective date cannot be after retirement date.");

		Designation designation = current != null ? current.getDesignation() : null;
		if (designation == null && StringUtils.hasText(employee.getDesignation()))
			designation = designationRepository.findByNameIgnoreCaseAndActiveTrue(employee.getDesignation().trim())
					.orElse(null);
		if (designation == null)
			throw new BusinessValidationException("Employee designation is required before approving transfer.");

		EmployeeServiceHistory next = EmployeeServiceHistory.builder().employee(employee)
				.designation(designation).accountType(transfer.getAccountType()).office(transfer.getOffice())
				.location(current != null ? current.getLocation() : null).fromDate(effective).toDate(null)
                .sourceTransferId(transfer.getId())
                .orderNumber(transfer.getSanctionNumber()).orderDate(null)
				.remarks("Transferred from " + safe(transfer.getFromOfficeType()) + " / "
						+ safe(transfer.getFromOfficeName()) + " to " + safe(transfer.getOfficeType()) + " / "
						+ safe(transfer.getOfficeName()) + ". Transfer ID: " + transfer.getId())
				.build();
        for (EmployeeTransferAttachment doc : transfer.getAttachments()) {
            next.getDocuments().add(com.gov.ems.entity.EmployeeServiceHistoryDocument.builder()
                    .history(next).documentType(doc.getDocumentType()).storageKey(doc.getStorageKey())
                    .fileName(doc.getFileName()).contentType(doc.getContentType()).fileSize(doc.getFileSize()).build());
            if ("TRANSFER_ORDER".equals(doc.getDocumentType())) {
                next.setOrderCopyStorageKey(doc.getStorageKey());
                next.setOrderCopyFileName(doc.getFileName());
                next.setOrderCopyContentType(doc.getContentType());
                next.setOrderCopyFileSize(doc.getFileSize());
            }
        }
        // Legacy approved requests still expose their old single transfer order copy.
        if (next.getOrderCopyStorageKey() == null && StringUtils.hasText(transfer.getAttachmentStorageKey())) {
            next.setOrderCopyStorageKey(transfer.getAttachmentStorageKey());
            next.setOrderCopyFileName(transfer.getAttachmentFileName());
            next.setOrderCopyContentType(transfer.getAttachmentContentType());
            next.setOrderCopyFileSize(transfer.getAttachmentFileSize());
        }
        if (!StringUtils.hasText(next.getOrderNumber()) || !StringUtils.hasText(next.getOrderCopyStorageKey()))
            throw new BusinessValidationException(
                    "Transfer cannot be approved until both Sanction/Order Number and Transfer Order copy are saved.");
        serviceHistoryRepository.save(next);

		employee.setAccountType(transfer.getAccountType());
		employee.setOfficeType(transfer.getOfficeType());
		employee.setOfficeName(transfer.getOfficeName());
		employee.setDesignation(designation.getName());
		employee.setUpdatedBy(approver);
		employeeRepository.save(employee);

		userRepository.findByEmployeeCode(employee.getEmployeeCode()).ifPresent(employeeUser -> {
			employeeUser.setOfficeType(transfer.getOfficeType());
			employeeUser.setOfficeName(transfer.getOfficeName());
			userRepository.save(employeeUser);
		});
		transfer.setStatus("APPROVED");
	}

    private boolean hasTransferOrder(EmployeeTransfer transfer) {
        boolean typedOrder = transfer.getAttachments() != null && transfer.getAttachments().stream()
                .anyMatch(doc -> "TRANSFER_ORDER".equals(doc.getDocumentType())
                        && StringUtils.hasText(doc.getStorageKey()));
        return typedOrder || StringUtils.hasText(transfer.getAttachmentStorageKey());
    }

    private LocalDate submittedFromDate(EmployeeTransfer transfer) {
        if (transfer.getRequestedFromDate() != null) return transfer.getRequestedFromDate();
        if (transfer.getCreatedAt() != null) return transfer.getCreatedAt().toLocalDate();
        return LocalDate.now();
    }

    private void validateEffectiveDate(LocalDate date, EmployeeProfile employee) {
        if (date == null)
            throw new BusinessValidationException("Transfer From Date is required.");
        if (employee.getDateOfBirth() != null && !date.isAfter(employee.getDateOfBirth()))
            throw new BusinessValidationException("Transfer From Date must be after the employee's Date of Birth.");
        if (employee.getRetirementDate() != null && date.isAfter(employee.getRetirementDate()))
            throw new BusinessValidationException("Transfer From Date cannot be after the employee's Retirement Date.");
    }

    private String appendRemarks(String existing, String message) {
		return StringUtils.hasText(existing) ? existing + " | " + message : message;
	}

	private String safe(String value) {
		return value == null ? "" : value;
	}

	@Transactional(readOnly = true)
	public List<EmployeeTransfer> departmentAdminPending(UserPrincipal user) {
		if (user == null || !RoleCode.DEPARTMENT_ADMIN.name().equals(user.getRoleCode()))
			throw new UnauthorizedAccessException("Only Department Admin can view department transfer status.");
		if (!StringUtils.hasText(user.getOfficeType()) || !StringUtils.hasText(user.getOfficeName()))
			return transferRepository.findLatestByStatus("PENDING");
		return transferRepository.findLatestByStatusAndDestinationOffice(
                    "PENDING", user.getOfficeType(), user.getOfficeName());
	}

	@Transactional(readOnly = true)
	public List<EmployeeTransfer> completedLast30Days(UserPrincipal user) {
		if (user == null) throw new UnauthorizedAccessException("Authentication is required.");
		LocalDateTime from = LocalDateTime.now().minusDays(30);
		if (RoleCode.SUPER_ADMIN.name().equals(user.getRoleCode()))
			return transferRepository.findLatestApprovedSince(from);
		if (RoleCode.DEPARTMENT_ADMIN.name().equals(user.getRoleCode())) {
			if (!StringUtils.hasText(user.getOfficeType()) || !StringUtils.hasText(user.getOfficeName()))
				return transferRepository.findLatestApprovedSince(from);
			return transferRepository.findLatestApprovedSinceByDestinationOffice(
                        from, user.getOfficeType(), user.getOfficeName());
		}
		return List.of();
	}

    /** Shows original request, reviewer feedback, and final decision across older attempts. */
    public record RemarkItem(LocalDateTime at, String performedBy, String action, String message) { }

    @Transactional(readOnly = true)
    public Map<Long, List<RemarkItem>> remarkTimeline(List<EmployeeTransfer> visible, UserPrincipal user) {
        Map<Long, List<RemarkItem>> results = new java.util.LinkedHashMap<>();
        if (visible == null || user == null) return results;
        for (EmployeeTransfer current : visible) {
            if (current == null || current.getEmployee() == null) continue;
            Long employeeId = current.getEmployee().getId();
            if (results.containsKey(employeeId)) continue;
            List<RemarkItem> entries = new ArrayList<>();
            for (EmployeeTransfer old : transferRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId)) {
                boolean permitted = RoleCode.SUPER_ADMIN.name().equals(user.getRoleCode())
                        || (RoleCode.OFFICE_ADMIN_CREATER.name().equals(user.getRoleCode())
                            && old.getMaker() != null && user.getId().equals(old.getMaker().getId()))
                        || (RoleCode.OFFICE_ADMIN_APPROVER.name().equals(user.getRoleCode())
                            && same(user.getOfficeType(), old.getOfficeType())
                            && same(user.getOfficeName(), old.getOfficeName()));
                if (!permitted) continue;
                String makerEmail = old.getMaker() == null ? "Creator" : old.getMaker().getEmail();
                entries.add(new RemarkItem(old.getCreatedAt(), makerEmail, "SUBMITTED",
                        StringUtils.hasText(old.getRemarks()) ? old.getRemarks() : "Transfer request submitted"));
                if ("REVERTED".equals(old.getStatus()))
                    entries.add(new RemarkItem(old.getDecidedAt(),
                            old.getApprover() == null ? "Approver" : old.getApprover().getEmail(),
                            "REVERTED", old.getRevertMessage()));
                if ("APPROVED".equals(old.getStatus()))
                    entries.add(new RemarkItem(old.getDecidedAt(),
                            old.getApprover() == null ? "Approver" : old.getApprover().getEmail(),
                            "APPROVED", StringUtils.hasText(old.getApprovalRemarks())
                                    ? old.getApprovalRemarks() : "Transfer approved"));
            }
            entries.sort(java.util.Comparator.comparing(RemarkItem::at,
                    java.util.Comparator.nullsFirst(java.util.Comparator.naturalOrder())));
            results.put(employeeId, entries);
        }
        return results;
    }

	@Transactional(readOnly = true)
	public List<EmployeeTransfer> recentHistory(UserPrincipal user) {
		if (RoleCode.SUPER_ADMIN.name().equals(user.getRoleCode()))
			return transferRepository.findLatestPerEmployee();
		if (RoleCode.OFFICE_ADMIN_CREATER.name().equals(user.getRoleCode()))
			return transferRepository.findLatestByMaker(user.getId());
		if (RoleCode.OFFICE_ADMIN_APPROVER.name().equals(user.getRoleCode()))
			return transferRepository.findLatestByDestinationOffice(
                        user.getOfficeType(), user.getOfficeName());
		return List.of();
	}

    private void validateMandatoryDocuments(EmployeeTransferRequest request) {
        if (request.getTransferOrder() == null || request.getTransferOrder().isEmpty())
            throw new BusinessValidationException("Transfer Order attachment is mandatory.");
        if (request.getMovementOrder() == null || request.getMovementOrder().isEmpty())
            throw new BusinessValidationException("Movement Order attachment is mandatory.");
        if (request.getReleaseOrder() == null || request.getReleaseOrder().isEmpty())
            throw new BusinessValidationException("Release Order attachment is mandatory.");
        for (MultipartFile file : new MultipartFile[]{request.getTransferOrder(), request.getMovementOrder(),
                request.getReleaseOrder(), request.getJoiningLetter()}) {
            if (file == null || file.isEmpty()) continue;
            validateAttachment(file);
        }
    }

    private void validateAttachment(MultipartFile file) {
        String contentType = file.getContentType();
        if (contentType == null || !java.util.Set.of("application/pdf", "image/jpeg", "image/png").contains(contentType))
            throw new BusinessValidationException("Transfer documents must be PDF, JPG or PNG.");
        if (file.getSize() <= 0 || file.getSize() > 5L * 1024L * 1024L)
            throw new BusinessValidationException("Each transfer document must be at most 5 MB.");
        // Verify the file signature instead of trusting the browser-supplied content type.
        try (java.io.InputStream stream = file.getInputStream()) {
            byte[] header = stream.readNBytes(8);
            boolean pdf = contentType.equals("application/pdf") && header.length >= 5
                    && header[0]=='%' && header[1]=='P' && header[2]=='D' && header[3]=='F' && header[4]=='-';
            boolean jpg = contentType.equals("image/jpeg") && header.length >= 3
                    && (header[0] & 0xFF)==0xFF && (header[1] & 0xFF)==0xD8 && (header[2] & 0xFF)==0xFF;
            boolean png = contentType.equals("image/png") && header.length >= 8
                    && (header[0] & 0xFF)==137 && header[1]==80 && header[2]==78 && header[3]==71
                    && header[4]==13 && header[5]==10 && (header[6] & 0xFF)==26 && header[7]==10;
            if (!pdf && !jpg && !png)
                throw new BusinessValidationException("Transfer attachment content does not match its PDF/JPG/PNG type.");
        } catch (IOException e) {
            throw new BusinessValidationException("Unable to read transfer attachment.");
        }
    }

    private void saveTypedAttachments(EmployeeTransfer transfer, EmployeeProfile employee, EmployeeTransferRequest request) {
        Map<String, MultipartFile> files = new java.util.LinkedHashMap<>();
        files.put("TRANSFER_ORDER", request.getTransferOrder());
        files.put("MOVEMENT_ORDER", request.getMovementOrder());
        files.put("RELEASE_ORDER", request.getReleaseOrder());
        files.put("JOINING_LETTER", request.getJoiningLetter());
        Path root = Paths.get(storageRoot).toAbsolutePath().normalize();
        List<Path> uploaded = new ArrayList<>();
        try {
            for (Map.Entry<String, MultipartFile> entry : files.entrySet()) {
                MultipartFile file = entry.getValue();
                if (file == null || file.isEmpty()) continue;
                String ct = file.getContentType();
                String ext = "application/pdf".equals(ct) ? ".pdf"
                        : "image/png".equals(ct) ? ".png" : ".jpg";
                String key = UUID.randomUUID().toString() + ext;
                Path employeeDir = root.resolve("transfers").resolve(employee.getId().toString()).normalize();
                Path target = employeeDir.resolve(key).normalize();
                if (!target.startsWith(root)) throw new BusinessValidationException("Invalid document storage path.");
                Files.createDirectories(target.getParent());
                Files.copy(file.getInputStream(), target);
                uploaded.add(target);
                String originalName = file.getOriginalFilename() == null ? "attachment" : file.getOriginalFilename();
                String cleanName = Paths.get(originalName.replace('\\', '/')).getFileName().toString();
                String savedKey = root.relativize(target).toString().replace('\\', '/');
                String savedName = cleanName.length() > 255 ? cleanName.substring(0, 255) : cleanName;
                transfer.getAttachments().add(EmployeeTransferAttachment.builder()
                        .transfer(transfer).documentType(entry.getKey())
                        .storageKey(savedKey).fileName(savedName)
                        .contentType(ct).fileSize(file.getSize()).build());
                if ("TRANSFER_ORDER".equals(entry.getKey())) {
                    // Keep the existing single-order-copy metadata populated as well.
                    // Older service history/report screens still read these fields.
                    transfer.setAttachmentStorageKey(savedKey);
                    transfer.setAttachmentFileName(savedName);
                    transfer.setAttachmentContentType(ct);
                    transfer.setAttachmentFileSize(file.getSize());
                }
            }
        } catch (Exception e) {
            cleanupUploaded(uploaded);
            if (e instanceof BusinessValidationException ex) throw ex;
            throw new BusinessValidationException("Unable to store transfer documents.");
        }
        // Filesystem is not transactional: remove newly saved files if PostgreSQL rolls back.
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) cleanupUploaded(uploaded);
                }
            });
        }
    }

    private void cleanupUploaded(List<Path> paths) {
        for (Path path : paths) {
            try { Files.deleteIfExists(path); } catch (IOException ignored) { /* best-effort rollback cleanup */ }
        }
    }

    @Transactional(readOnly = true)
    public Path attachmentPath(Long id, String documentType, UserPrincipal user) {
        EmployeeTransfer t = transferRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transfer request not found."));
        authorizeAttachment(t, user);
        EmployeeTransferAttachment doc = t.getAttachments().stream()
                .filter(a -> a.getDocumentType().equals(documentType)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Transfer document not found."));
        return resolveAttachmentPath(doc.getStorageKey());
    }

    private void authorizeAttachment(EmployeeTransfer t, UserPrincipal user) {
        if (user == null) throw new UnauthorizedAccessException("Authentication is required.");
        boolean allowed = RoleCode.SUPER_ADMIN.name().equals(user.getRoleCode());
        if (RoleCode.OFFICE_ADMIN_APPROVER.name().equals(user.getRoleCode()))
            allowed = same(user.getOfficeType(), t.getOfficeType()) && same(user.getOfficeName(), t.getOfficeName());
        if (RoleCode.OFFICE_ADMIN_CREATER.name().equals(user.getRoleCode()))
            allowed = t.getMaker() != null && t.getMaker().getId().equals(user.getId());
        if (!allowed) throw new UnauthorizedAccessException("You are not authorized to access this transfer attachment.");
    }

    private Path resolveAttachmentPath(String key) {
        if (!StringUtils.hasText(key)) throw new ResourceNotFoundException("Transfer attachment not found.");
        Path root = Paths.get(storageRoot).toAbsolutePath().normalize();
        Path p = root.resolve(key).normalize();
        if (!p.startsWith(root) || !Files.isRegularFile(p))
            throw new ResourceNotFoundException("Transfer attachment could not be read.");
        return p;
    }

	@Transactional(readOnly = true)
	public Path attachmentPath(Long id, UserPrincipal user) {
		EmployeeTransfer t = transferRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Transfer request not found."));
        authorizeAttachment(t, user);
        return resolveAttachmentPath(t.getAttachmentStorageKey());
	}

	private String normalize(String s) {
		return StringUtils.hasText(s) ? s.trim() : "";
	}

	private void requireCreator(UserPrincipal u) {
		if (u == null || !(RoleCode.OFFICE_ADMIN_CREATER.name().equals(u.getRoleCode())
				|| RoleCode.SUPER_ADMIN.name().equals(u.getRoleCode())))
			throw new UnauthorizedAccessException("Only Office Admin Creater or Super Admin can initiate transfers.");
	}

	private void requireApprover(UserPrincipal u) {
		if (u == null || !(RoleCode.OFFICE_ADMIN_APPROVER.name().equals(u.getRoleCode())
				|| RoleCode.SUPER_ADMIN.name().equals(u.getRoleCode())))
			throw new UnauthorizedAccessException("Only Office Admin Approver or Super Admin can review transfers.");
	}

	private void requireScope(UserPrincipal u) {
		if (!StringUtils.hasText(u.getOfficeType()) || !StringUtils.hasText(u.getOfficeName()))
			throw new UnauthorizedAccessException("Your user is not associated with an Office Type and Office.");
	}

	private void validateScope(EmployeeProfile e, UserPrincipal u) {
		requireScope(u);
		if (!same(u.getOfficeType(), e.getOfficeType()) || !same(u.getOfficeName(), e.getOfficeName()))
			throw new UnauthorizedAccessException("Employee is outside your Office Type and Office scope.");
	}

	private boolean same(String a, String b) {
		return StringUtils.hasText(a) && StringUtils.hasText(b) && normalize(a).equalsIgnoreCase(normalize(b));
	}
}