package com.gov.ems.entity;

import jakarta.persistence.*;
import lombok.*;

/** Documents stored with a service-history entry, including approved transfer documents. */
@Entity
@Table(name = "employee_service_history_documents", uniqueConstraints = {
    @UniqueConstraint(name = "uq_service_history_document_type", columnNames = {"service_history_id", "document_type"})
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeServiceHistoryDocument {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "service_history_id", nullable = false)
    private EmployeeServiceHistory history;
    @Column(name = "document_type", nullable = false, length = 32)
    private String documentType;
    @Column(name = "storage_key", nullable = false, length = 500)
    private String storageKey;
    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;
    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;
    @Column(name = "file_size", nullable = false)
    private Long fileSize;
}
