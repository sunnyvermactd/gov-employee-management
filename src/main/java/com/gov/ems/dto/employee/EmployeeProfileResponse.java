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
    private LocalDate dateOfBirth;
    private Gender gender;
    private String mobileNo;
    private String email;
    private String designation;
    private Long departmentId;
    private String departmentCode;
    private String departmentName;
    private LocalDate joiningDate;
    private EmployeeType employeeType;
    private String address;
    private String district;
    private String state;
    private String pinCode;
    private String emergencyContact;
    private EmploymentStatus employmentStatus;
    private ApprovalStatus approvalStatus;
    private String createdByName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
