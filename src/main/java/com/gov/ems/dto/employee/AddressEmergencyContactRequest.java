package com.gov.ems.dto.employee;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request model owned by the Address & Emergency Contact wizard step.
 * Keeping this separate prevents address/contact fields from leaking into
 * Personal Information validation and navigation.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AddressEmergencyContactRequest {

    @NotBlank(message = "Address is required")
    @Size(max = 255, message = "Address cannot exceed 255 characters")
    private String address;

    @NotBlank(message = "State is required")
    private String state;

    @NotBlank(message = "District is required")
    private String district;

    @NotBlank(message = "PIN Code is required")
    @Pattern(regexp = "^[1-9][0-9]{5}$", message = "PIN Code must be a valid 6-digit Indian PIN code")
    private String pinCode;

    @Size(max = 100, message = "Emergency Contact cannot exceed 100 characters")
    private String emergencyContact;

    @Pattern(regexp = "^$|PERMANENT|TEMPORARY", message = "Choose Permanent or Temporary address")
    private String additionalAddressType;
    @Size(max = 255, message = "Permanent/Temporary address cannot exceed 255 characters")
    private String additionalAddress;
    private String additionalState;
    private String additionalDistrict;
    @Pattern(regexp = "^$|^[1-9][0-9]{5}$", message = "Additional address PIN Code must be 6 digits")
    private String additionalPinCode;
}
