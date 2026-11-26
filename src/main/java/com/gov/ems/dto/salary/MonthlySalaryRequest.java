package com.gov.ems.dto.salary;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class MonthlySalaryRequest {
    private Long recordId;
    @NotNull private LocalDate salaryPeriod;
    @DecimalMin("0.00") private BigDecimal pay;
    @DecimalMin("0.00") private BigDecimal gradePay;
    @DecimalMin("0.00") private BigDecimal basicPay;
    @DecimalMin("0.00") private BigDecimal dearnessAllowance;
    @DecimalMin("0.00") private BigDecimal houseRent;
    @DecimalMin("0.00") private BigDecimal medicalAllowance;
    @DecimalMin("0.00") private BigDecimal others;
    @DecimalMin("0.00") private BigDecimal gpfSubscription;
    @DecimalMin("0.00") private BigDecimal gis;
    @DecimalMin("0.00") private BigDecimal ptax;
    private String remarks;
}
