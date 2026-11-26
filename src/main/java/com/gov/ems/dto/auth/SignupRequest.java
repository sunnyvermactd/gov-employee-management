package com.gov.ems.dto.auth;

import com.gov.ems.common.enums.RoleCode;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class SignupRequest {
    @NotBlank(message = "Full name is required")
    @Size(min = 3, max = 100, message = "Full name must be between 3 and 100 characters")
    private String fullName;
    @NotBlank(message = "Email is required") @Email(message = "Invalid email address")
    private String email;
    @NotBlank(message = "Mobile number is required")
    @Pattern(regexp = "^[6-9][0-9]{9}$", message = "Invalid mobile number")
    private String mobileNo;
    @Builder.Default private RoleCode requestedRole = RoleCode.OFFICE_ADMIN_CREATER;
    @Builder.Default private String otpChannel = "SMS";
    // Office scope is mandatory for OFFICE_ADMIN_CREATER/OFFICE_ADMIN_APPROVER and deliberately optional for SUPER_ADMIN.
    private String officeType;
    private String officeName;
    private String departmentDesignation;
    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 20, message = "Password must be between 8 and 20 characters")
    @Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&#])[A-Za-z\\d@$!%*?&#]{8,20}$",
            message = "Password must contain at least one uppercase letter, one lowercase letter, one number, and one special character")
    private String password;
    @NotBlank(message = "Confirm password is required") private String confirmPassword;
}
