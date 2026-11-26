package com.gov.ems.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import java.time.LocalDateTime;
import java.time.LocalDate;

@Entity
@Table(name="employee_transfer_details", indexes={
    @Index(name="idx_transfer_employee", columnList="employee_id"),
    @Index(name="idx_transfer_status_scope", columnList="status,office_type,office_name"),
    @Index(name="idx_transfer_created", columnList="created_at")})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeTransfer {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;

    @ManyToOne(fetch=FetchType.LAZY, optional=false)
    @JoinColumn(name="employee_id", nullable=false) private EmployeeProfile employee;

    @Column(name="from_account_type", length=50) private String fromAccountType;
    @Column(name="from_office_type", length=100) private String fromOfficeType;
    @Column(name="from_office_name", length=200) private String fromOfficeName;
    @Column(name="account_type", length=50) private String accountType;
    @Column(name="office_type", nullable=false, length=100) private String officeType;
    @Column(name="office_name", nullable=false, length=200) private String officeName;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="office_id") private com.gov.ems.master.entity.OfficeMaster office;

    @Column(nullable=false, length=20) @Builder.Default private String status="PENDING";
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="maker_id", nullable=false) private AppUser maker;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="approver_id") private AppUser approver;

    // New transfers use typed attachments. Older single-file rows remain downloadable.
    @OneToMany(mappedBy="transfer", cascade=CascadeType.ALL, orphanRemoval=true, fetch=FetchType.EAGER)
    @OrderBy("documentType ASC")
    @Builder.Default private java.util.List<EmployeeTransferAttachment> attachments = new java.util.ArrayList<>();

    @Column(name="attachment_storage_key", length=500) private String attachmentStorageKey;
    @Column(name="attachment_file_name", length=255) private String attachmentFileName;
    @Column(name="attachment_content_type", length=100) private String attachmentContentType;
    @Column(name="attachment_file_size") private Long attachmentFileSize;
    @Column(name="sanction_number", length=100) private String sanctionNumber;
    // Creator-selected start date, defaulted on submission. Never rewrite after approval.
    @Column(name="requested_from_date") private LocalDate requestedFromDate;
    // Final date selected by Approver, or the Creator/submission date when not overridden.
    @Column(name="approved_from_date") private LocalDate approvedFromDate;
    // Maker's message is never overwritten by the approver.
    @Column(length=1000) private String remarks;
    @Column(name="approval_remarks", length=1000) private String approvalRemarks;
    // Required reviewer feedback when a request is returned for modification.
    // Kept separate from the creator's original remarks.
    @Column(name="revert_message", length=1000) private String revertMessage;
    @CreationTimestamp @Column(name="created_at", updatable=false) private LocalDateTime createdAt;
    @Column(name="decided_at") private LocalDateTime decidedAt;
}