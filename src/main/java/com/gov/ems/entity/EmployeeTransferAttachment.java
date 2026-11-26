package com.gov.ems.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name="employee_transfer_attachments", uniqueConstraints={
    @UniqueConstraint(name="uq_employee_transfer_attachment_type", columnNames={"transfer_id", "document_type"})
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeTransferAttachment {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false)
    @JoinColumn(name="transfer_id", nullable=false)
    private EmployeeTransfer transfer;
    @Column(name="document_type", nullable=false, length=32)
    private String documentType;
    @Column(name="storage_key", nullable=false, length=500)
    private String storageKey;
    @Column(name="file_name", nullable=false, length=255)
    private String fileName;
    @Column(name="content_type", nullable=false, length=100)
    private String contentType;
    @Column(name="file_size", nullable=false)
    private Long fileSize;
}
