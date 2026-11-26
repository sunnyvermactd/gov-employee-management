package com.gov.ems.dto.employee;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import lombok.*;
import java.math.BigDecimal;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class EmployeeSalaryRequest {
    public Long recordId;

    @DecimalMin(value="8000", message="Basic Pay must be between 8,000 and 8,00,000.")
    @DecimalMax(value="800000", message="Basic Pay must be between 8,000 and 8,00,000.")
    @NotNull(message = "Basic Pay is required.")
    @DecimalMin(value = "8000", message = "Basic Pay must be a numeric value between 8,000 and 8,00,000.")
    @DecimalMax(value = "800000", message = "Basic Pay must be a numeric value between 8,000 and 8,00,000.")
    public BigDecimal basicPay;

    @DecimalMin(value="2000", message="Grade Pay must be between 2,000 and 8,00,000.")
    @DecimalMax(value="800000", message="Grade Pay must be between 2,000 and 8,00,000.")
    @DecimalMin(value = "2000", message = "Grade Pay must be a numeric value between 2,000 and 8,00,000.")
    @DecimalMax(value = "800000", message = "Grade Pay must be a numeric value between 2,000 and 8,00,000.")
    public BigDecimal gradePay;
    public LocalDate effectiveFrom; public LocalDate effectiveTo; public String payScale; public String payLevel; public String remarks;
}