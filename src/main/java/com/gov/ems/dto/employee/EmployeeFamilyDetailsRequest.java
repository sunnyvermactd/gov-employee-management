package com.gov.ems.dto.employee;
import java.time.LocalDate;
import lombok.*;
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeFamilyDetailsRequest {
    private String fatherName; private LocalDate fatherDob;
    private String motherName; private LocalDate motherDob;
    private String spouseName; private LocalDate spouseDob;
    @Builder.Default private java.util.List<EmployeeFamilyChildRequest> sons = new java.util.ArrayList<>();
    @Builder.Default private java.util.List<EmployeeFamilyChildRequest> daughters = new java.util.ArrayList<>();
}
