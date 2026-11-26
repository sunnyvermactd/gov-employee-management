package com.gov.ems.dto.salary;

import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class MonthlySalaryResponse {
    private Long id;
    private Long employeeId;
    private String employeeCode;
    private String employeeName;
    private String officeType;
    private String officeName;
    private LocalDate salaryPeriod;
    private BigDecimal pay;
    private BigDecimal gradePay;
    private BigDecimal basicPay;
    private BigDecimal dearnessAllowance;
    private BigDecimal houseRent;
    private BigDecimal medicalAllowance;
    private BigDecimal others;
    private BigDecimal grossPay;
    private BigDecimal gpfSubscription;
    private BigDecimal gis;
    private BigDecimal ptax;
    private BigDecimal totalDeduction;
    private BigDecimal netAmount;
    private String remarks;
}
