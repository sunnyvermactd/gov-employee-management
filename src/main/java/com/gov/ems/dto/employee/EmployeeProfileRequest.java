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

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployeeProfileRequest {

    @NotBlank(message = "Full name is required")
    @Size(min = 2, max = 100, message = "Full name must be between 2 and 100 characters")
    private String fullName;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dateOfBirth;

    private Gender gender;

    @Pattern(
        regexp = "^[6-9][0-9]{9}$",
        message = "Invalid mobile number"
    )
    private String mobileNo;

    @Email(message = "Invalid email format")
    private String email;

    @NotBlank(message = "Designation is required")
    private String designation;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate joiningDate;

    private EmployeeType employeeType;

    private String address;

    private String district;

    private String state;

    @Pattern(regexp = "^[1-9][0-9]{5}$", message = "Invalid Indian PIN code")
    private String pinCode;

    private String emergencyContact;

    private EmploymentStatus employmentStatus;
}
