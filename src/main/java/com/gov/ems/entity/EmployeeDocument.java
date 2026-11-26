package com.gov.ems.entity;
import jakarta.persistence.*; import lombok.*; import org.hibernate.annotations.CreationTimestamp; import org.hibernate.annotations.UpdateTimestamp; import java.time.*;
@Entity @Table(name="employee_documents", indexes=@Index(name="idx_document_employee", columnList="employee_id"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeDocument {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="employee_id", nullable=false) private EmployeeProfile employee;
 @Column(name="document_type", nullable=false, length=100) private String documentType;
 @Column(name="document_name", length=250) private String documentName;
 @Column(name="file_name", nullable=false, length=255) private String fileName;
 @Column(name="storage_key", nullable=false, unique=true, length=500) private String storageKey;
 @Column(name="content_type", length=100) private String contentType;
 @Column(name="file_size") private Long fileSize;
 @Column(name="document_number", length=150) private String documentNumber;
 @Column(name="document_date") private LocalDate documentDate;
 @CreationTimestamp @Column(name="created_at", updatable=false) private LocalDateTime createdAt;
 @UpdateTimestamp @Column(name="updated_at") private LocalDateTime updatedAt;
}
