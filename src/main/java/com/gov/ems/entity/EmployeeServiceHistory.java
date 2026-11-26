package com.gov.ems.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import java.time.*;

@Entity
@Table(name = "employee_service_history", indexes = { @Index(name = "idx_service_employee", columnList = "employee_id"),
		@Index(name = "idx_service_dates", columnList = "from_date,to_date") })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployeeServiceHistory implements com.gov.ems.validation.DateRangeRecord {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "employee_id", nullable = false)
	private EmployeeProfile employee;
	
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "designation_id", nullable = false)
	private Designation designation;

	@Column(name = "account_type", length = 50)
	private String accountType;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "office_id")
	private com.gov.ems.master.entity.OfficeMaster office;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "location_id")
	private Location location;
	
	@Column(name = "from_date", nullable = false)
	private LocalDate fromDate;
	@Column(name = "to_date")
	private LocalDate toDate;
	
    // Set on approval; allows audit tracing back to the original transfer request.
    @Column(name = "source_transfer_id")
    private Long sourceTransferId;

    @OneToMany(mappedBy = "history", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("documentType ASC")
    @Builder.Default
    private java.util.List<EmployeeServiceHistoryDocument> documents = new java.util.ArrayList<>();

	@Column(name = "order_number", length = 100)
	private String orderNumber;
	
	@Column(name = "order_date")
	private LocalDate orderDate;
	
	@Column(name = "order_copy_storage_key", length = 500)
	private String orderCopyStorageKey;
	
	@Column(name = "order_copy_file_name", length = 255)
	private String orderCopyFileName;
	
	@Column(name = "order_copy_content_type", length = 100)
	private String orderCopyContentType;
	
	@Column(name = "order_copy_file_size")
	private Long orderCopyFileSize;
	
	@Column(length = 1000)
	private String remarks;
	
	@CreationTimestamp
	@Column(name = "created_at", updatable = false)
	private LocalDateTime createdAt;
	
	@UpdateTimestamp
	@Column(name = "updated_at")
	private LocalDateTime updatedAt;

	@Override
	public LocalDate getStartDate() {
		return fromDate;
	}

	@Override
	public LocalDate getEndDate() {
		return toDate;
	}
}
