package com.gov.ems.dto.employee;

import java.time.LocalDate;
import org.springframework.web.multipart.MultipartFile;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class EmployeeServiceHistoryRequest {
    private Long recordId;
    private String officeTypeCode;
    private Long designationId;
    private Long officeId;
    private Long locationId;
    private LocalDate fromDate;
    private LocalDate toDate;
    private String orderNumber;
    private LocalDate orderDate;
    private String remarks;
    // Structured service-history attachments; 3 required on a new entry.
    @JsonIgnore private MultipartFile transferOrder;
    @JsonIgnore private MultipartFile movementOrder;
    @JsonIgnore private MultipartFile releaseOrder;
    @JsonIgnore private MultipartFile joiningLetter;
    // Legacy single order-copy retained for existing records.
    @JsonIgnore private MultipartFile orderCopy;
}
