package com.gov.ems.entity;

import com.gov.ems.common.enums.EmployeeType;
import com.gov.ems.common.enums.EmploymentStatus;
import com.gov.ems.common.enums.Gender;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "employee_profiles", indexes = { @Index(name = "idx_emp_code", columnList = "employee_code"),
		@Index(name = "idx_emp_office_scope", columnList = "office_type,office_name") })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployeeProfile {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "employee_code", nullable = false, unique = true, length = 50)
	private String employeeCode;

	@Column(name = "full_name", nullable = false, length = 100)
	private String fullName;

	@Column(name = "date_of_birth")
	private LocalDate dateOfBirth;

	@Enumerated(EnumType.STRING)
	@Column(length = 20)
	private Gender gender;

    @Column(name = "marital_status", length = 20)
    private String maritalStatus;

	/** Government-standard disability/PwBD information. */
	@Column(name = "pwbd")
	@Builder.Default
	private boolean pwbd = false;
	@Column(name = "disability_type", length = 100)
	private String disabilityType;
	@Column(name = "disability_percentage")
	private Integer disabilityPercentage;
	@Column(name = "udid_number", length = 50)
	private String udidNumber;

	@Column(name = "mobile_no", length = 15)
	private String mobileNo;

	@Column(length = 150)
	private String email;

	/**
	 * Legacy text retained for backward compatibility. New records use
	 * designationId/service history.
	 */
	@Column(length = 100)
	@Deprecated
	private String designation;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "caste_id")
	private Caste caste;

	@Column(name = "father_name", length = 100)
	private String fatherName;
	@Column(name = "father_dob")
	private LocalDate fatherDob;
	@Column(name = "mother_name", length = 100)
	private String motherName;
	@Column(name = "mother_dob")
	private LocalDate motherDob;
	@Column(name = "spouse_name", length = 100)
	private String spouseName;
	@Column(name = "spouse_dob")
	private LocalDate spouseDob;

    // Preserve existing son/daughter tables, order, and child_name values.
    // The additive migration supplies child_dob (nullable for historic records).
    @ElementCollection
    @CollectionTable(name = "employee_son_names", joinColumns = @JoinColumn(name = "employee_id"))
    @OrderColumn(name = "name_order")
    @Builder.Default
    private java.util.List<EmployeeFamilyChild> sonChildren = new java.util.ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "employee_daughter_names", joinColumns = @JoinColumn(name = "employee_id"))
    @OrderColumn(name = "name_order")
    @Builder.Default
    private java.util.List<EmployeeFamilyChild> daughterChildren = new java.util.ArrayList<>();
	@Column(name = "alternate_mobile_no", length = 15)
	private String alternateMobileNo;
	@Column(name = "personal_email", length = 150)
	private String personalEmail;
	@Column(name = "official_email", length = 150)
	private String officialEmail;
	@Column(name = "pan_number", length = 20)
	private String panNumber;
	@Column(name = "gpf_number", columnDefinition = "text")
	private String gpfNumber;
	@Column(name = "pran_number", length = 100)
	private String pranNumber;
	@Column(name = "photo_storage_key", length = 500)
	private String photoStorageKey;
	@Column(name = "retirement_date")
	private LocalDate retirementDate;

	/** Authorization scope is based on office type + office, . */
	@Column(name = "office_type", length = 100)
	private String officeType;

	@Column(name = "account_type", length = 50)
	private String accountType;

	@Column(name = "office_name", length = 200)
	private String officeName;

	@OneToMany(mappedBy = "employee", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("fromDate DESC")
	@Builder.Default
	private java.util.List<EmployeeServiceHistory> serviceHistory = new java.util.ArrayList<>();

	@OneToMany(mappedBy = "employee", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("effectiveFrom DESC")
	@Builder.Default
	private java.util.List<EmployeeSalary> salaryHistory = new java.util.ArrayList<>();

	@OneToMany(mappedBy = "employee", cascade = CascadeType.ALL, orphanRemoval = true)
	@Builder.Default
	private java.util.List<EmployeeQualification> qualifications = new java.util.ArrayList<>();

	@OneToMany(mappedBy = "employee", cascade = CascadeType.ALL, orphanRemoval = true)
	@Builder.Default
	private java.util.List<EmployeeTraining> trainings = new java.util.ArrayList<>();

	@OneToMany(mappedBy = "employee", cascade = CascadeType.ALL, orphanRemoval = true)
	@Builder.Default
	private java.util.List<EmployeeSkill> skills = new java.util.ArrayList<>();

	@OneToMany(mappedBy = "employee", cascade = CascadeType.ALL, orphanRemoval = true)
	@Builder.Default
	private java.util.List<EmployeeDocument> documents = new java.util.ArrayList<>();

	@Column(name = "joining_date")
	private LocalDate joiningDate;

	@Enumerated(EnumType.STRING)
	@Column(name = "employee_type", length = 30)
	@Builder.Default
	private EmployeeType employeeType = EmployeeType.PERMANENT;

	@Column(length = 255)
	private String address;

	@Column(length = 100)
	private String district;

	@Column(length = 100)
	private String state;

	@Column(name = "pin_code", length = 10)
	private String pinCode;

	@Column(name = "emergency_contact", length = 100)
	private String emergencyContact;

    @Column(name = "additional_address_type", length = 20)
    private String additionalAddressType;
    @Column(name = "additional_address", length = 255)
    private String additionalAddress;
    @Column(name = "additional_state", length = 100)
    private String additionalState;
    @Column(name = "additional_district", length = 100)
    private String additionalDistrict;
    @Column(name = "additional_pin_code", length = 10)
    private String additionalPinCode;

	@Enumerated(EnumType.STRING)
	@Column(name = "employment_status", length = 30)
	@Builder.Default
	private EmploymentStatus employmentStatus = EmploymentStatus.ACTIVE;

	@CreationTimestamp
	@Column(name = "created_at", updatable = false)
	private LocalDateTime createdAt;

	@UpdateTimestamp
	@Column(name = "updated_at")
	private LocalDateTime updatedAt;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "created_by")
	private AppUser createdBy;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "updated_by")
	private AppUser updatedBy;
}
