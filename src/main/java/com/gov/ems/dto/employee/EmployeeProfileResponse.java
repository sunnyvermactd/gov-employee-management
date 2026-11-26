package com.gov.ems.dto.employee;

import com.gov.ems.common.enums.ApprovalStatus;
import com.gov.ems.common.enums.EmployeeType;
import com.gov.ems.common.enums.EmploymentStatus;
import com.gov.ems.common.enums.Gender;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployeeProfileResponse {
    private Long id;
    private String employeeCode;
    private String fullName;
    private String fatherName;
    private LocalDate fatherDob;
    private String motherName;
    private LocalDate motherDob;
    private String spouseName;
    private LocalDate spouseDob;
    private LocalDate dateOfBirth;
    private Gender gender;
    private String maritalStatus;
    private boolean pwbd;
    private String disabilityType;
    private Integer disabilityPercentage;
    private String udidNumber;
    private String mobileNo;
    private String alternateMobileNo;
    private String personalEmail;
    private String officialEmail;
    private String email;
    private Long casteId;
    private String casteName;
    private String panNumberMasked;
    private String gpfNumberMasked;
    private String pranNumberMasked;
    private String photoStorageKey;
    private LocalDate retirementDate;
    /** True when retirement is today or within the next 29 days. */
    private boolean retirementWithin30Days;
    private Long currentDesignationId;
    private String currentDesignationName;
    private Long currentOfficeId;
    private String currentOfficeName;
    private Long currentLocationId;
    private String currentLocationName;
    private String designation;
    private String officeType;
    private String accountType;
    private String officeName;
    private LocalDate joiningDate;
    private EmployeeType employeeType;
    private String address;
    private String district;
    private String state;
    private String pinCode;
    private String emergencyContact;
    private String additionalAddressType;
    private String additionalAddress;
    private String additionalState;
    private String additionalDistrict;
    private String additionalPinCode;
    private EmploymentStatus employmentStatus;
    private ApprovalStatus approvalStatus;
    private String createdByName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
