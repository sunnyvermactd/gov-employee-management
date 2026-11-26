package com.gov.ems.dto.employee;
import jakarta.validation.constraints.*;
import lombok.*;
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeBankDetailsRequest {
    @NotBlank(message="Account Number is required") @Pattern(regexp="^[0-9]{6,50}$", message="Account Number must contain 6 to 50 digits") private String accountNumber;
    @NotBlank(message="IFSC Code is required")
    @Size(min=11, max=11, message="IFSC Code must contain exactly 11 characters")
    @Pattern(regexp="^[A-Za-z]{4}0[A-Za-z0-9]{6}$", message="IFSC Code must be 11 characters in the format XXXX0XXXXXX")
    private String ifscCode;
    @NotBlank(message="Branch Name is required") @Size(max=200, message="Branch Name cannot exceed 200 characters") private String branchName;
}
