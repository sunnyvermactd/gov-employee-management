package com.gov.ems.master.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;

@Entity
@Table(name = "office_master", indexes = { @Index(name = "idx_office_master_type", columnList = "office_type_id") })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonDeserialize(as = OfficeMaster.class)
public class OfficeMaster {
	
	
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	@Column(name = "office_code", nullable = false, unique = true, length = 80)
	private String officeCode;
	@Column(name = "office_name", nullable = false, length = 200)
	private String officeName;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "office_type_id", nullable = false)
	private OfficeTypeMaster officeType;
	@Column(name = "display_order", nullable = false)
	@Builder.Default
	private Integer displayOrder = 0;
	@Column(nullable = false)
	@Builder.Default
	private boolean active = true;
	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;
	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	@PrePersist
	void prePersist() {
		if (createdAt == null)
			createdAt = LocalDateTime.now();
		if (updatedAt == null)
			updatedAt = createdAt;
	}

	@PreUpdate
	void preUpdate() {
		updatedAt = LocalDateTime.now();
	}
}
