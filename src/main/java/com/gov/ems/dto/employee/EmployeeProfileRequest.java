package com.gov.ems.dto.employee;

import com.gov.ems.common.enums.EmployeeType;
import com.gov.ems.common.enums.EmploymentStatus;
import com.gov.ems.common.enums.Gender;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployeeProfileRequest {

    @NotBlank(message = "Full name is required")
    @Size(min = 2, max = 100, message = "Full name must be between 2 and 100 characters")
    @Pattern(regexp = "^[A-Za-z]+(?:\\s+[A-Za-z]+)*$", message = "Full Name must contain alphabetic words separated by spaces only")
    private String fullName;
    private String fatherName;
    private String motherName;
    private String spouseName;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dateOfBirth;

    private Gender gender;
    @Pattern(regexp = "^$|SINGLE|MARRIED|DIVORCED|WIDOWED|SEPARATED", message = "Choose a valid Marital Status")
    private String maritalStatus;

    @NotNull(message = "Person with Benchmark Disability (PwBD) selection is required")
    private Boolean pwbd;
    private String disabilityType;
    @Min(value = 0, message = "Disability percentage cannot be below 0")
    @Max(value = 100, message = "Disability percentage cannot exceed 100")
    private Integer disabilityPercentage;
    private String udidNumber;

    @Pattern(
        regexp = "^$|^[6-9][0-9]{9}$",
        message = "Invalid mobile number"
    )
    private String mobileNo;

    @Pattern(regexp = "^$|^[6-9][0-9]{9}$", message = "Invalid alternate mobile number")
    private String alternateMobileNo;

    @Email(message = "Invalid personal email format")
    private String personalEmail;

    @Email(message = "Invalid official email format")
    private String officialEmail;

    @Email(message = "Email is Invalid")
    private String email;

    private Long casteId;
    @Pattern(regexp = "^$|^[A-Z]{5}[0-9]{4}[A-Z]$", message = "Invalid PAN number")
    private String panNumber;

    // Free text: no format or length restriction (stored in PostgreSQL TEXT).
    private String gpfNumber;

    @Pattern(regexp = "^$|^[0-9]{12}$", message = "Invalid PRAN number")
    private String pranNumber;
    private String photoStorageKey;
    private LocalDate retirementDate;
    /**
     * Designation is captured in the dedicated Current Posting step.
     * It must not be required while saving Personal Information.
     */
    private Long designationId;
    /**
     * High-level department designation used only when SUPER_ADMIN creates
     * a senior departmental employee. It is sourced from department_designation.
     */
    private Long departmentDesignationId;
    private Long officeId;
    private Long locationId;

    /** Legacy free-text designation; new records should provide designationId. */
    private String designation;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate joiningDate;

    private EmployeeType employeeType;

    private String address;

    private String district;

    private String state;

    private String pinCode;

    private String emergencyContact;

    private EmploymentStatus employmentStatus;


    /**
     * Repeatable profile sections submitted together with the employee master form.
     * The first blank row is a UI convenience and is ignored by the service.
     */
    @Builder.Default
    private List<EmployeeServiceHistoryRequest> serviceHistory = new ArrayList<>();

    @Builder.Default
    private List<EmployeeSalaryRequest> salaryHistory = new ArrayList<>();

    @Builder.Default
    private List<EmployeeQualificationRequest> qualifications = new ArrayList<>();

    @Builder.Default
    private List<EmployeeTrainingRequest> trainingSkills = new ArrayList<>();

    @Builder.Default
    private List<EmployeeDocumentRequest> documents = new ArrayList<>();


    /**
     * Employee must be at least 18 years old on the current date.
     */
    @AssertTrue(message = "Age is less than 18")
    public boolean isAgeValid() {
        if (dateOfBirth == null) {
            return true;
        }
        return !dateOfBirth.plusYears(18).isAfter(LocalDate.now());
    }


}
