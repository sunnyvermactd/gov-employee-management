package com.gov.ems.dto.employee;
import jakarta.validation.constraints.*; import lombok.*; import java.time.LocalDate;
@Data @NoArgsConstructor @AllArgsConstructor @Builder public class EmployeeLeaveRequest {
 @NotNull private Long leaveTypeId; @NotNull private LocalDate fromDate; @NotNull private LocalDate toDate; @Size(max=1000) private String reason; @Builder.Default private String dayType="FULL_DAY"; private String halfSession;
}
