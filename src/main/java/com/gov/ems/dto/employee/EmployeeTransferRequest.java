package com.gov.ems.dto.employee;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import org.springframework.web.multipart.MultipartFile;
import java.time.LocalDate;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class EmployeeTransferRequest {
    @NotBlank(message="Office Type is required.")
    private String officeTypeCode;
    @NotNull(message="Office is required.")
    private Long officeId;
    private String sanctionNumber;
    private LocalDate fromDate;
    private MultipartFile transferOrder;
    private MultipartFile movementOrder;
    private MultipartFile releaseOrder;
    private MultipartFile joiningLetter;
    private String remarks;
}
