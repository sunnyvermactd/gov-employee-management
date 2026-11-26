package com.gov.ems.master.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "department_designation")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DepartmentDesignation {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	@Column(nullable = false, unique = true, length = 50)
	private String code;
	@Column(nullable = false, length = 150)
	private String name;
	@Column(nullable = false)
	@Builder.Default
	private boolean active = true;
	@Column(name = "display_order", nullable = false)
	@Builder.Default
	private int displayOrder = 0;
}
