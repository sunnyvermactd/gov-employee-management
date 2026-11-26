package com.gov.ems.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "employee_monthly_salaries",
        uniqueConstraints = @UniqueConstraint(name = "uk_monthly_salary_employee_period", columnNames = {"employee_id", "salary_period"}),
        indexes = {
                @Index(name = "idx_monthly_salary_employee_period", columnList = "employee_id,salary_period"),
                @Index(name = "idx_monthly_salary_period", columnList = "salary_period"),
                @Index(name = "idx_monthly_salary_gross", columnList = "gross_pay")
        })
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeMonthlySalary {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private EmployeeProfile employee;

    /** First day of the salary month, e.g. 2025-03-01. */
    @Column(name = "salary_period", nullable = false)
    private LocalDate salaryPeriod;

    @Column(name = "pay", precision = 15, scale = 2, nullable = false)
    private BigDecimal pay;
    @Column(name = "grade_pay", precision = 15, scale = 2)
    private BigDecimal gradePay;
    @Column(name = "basic_pay", precision = 15, scale = 2, nullable = false)
    private BigDecimal basicPay;
    @Column(name = "dearness_allowance", precision = 15, scale = 2)
    private BigDecimal dearnessAllowance;
    @Column(name = "house_rent", precision = 15, scale = 2)
    private BigDecimal houseRent;
    @Column(name = "medical_allowance", precision = 15, scale = 2)
    private BigDecimal medicalAllowance;
    @Column(name = "others", precision = 15, scale = 2)
    private BigDecimal others;
    @Column(name = "gross_pay", precision = 15, scale = 2, nullable = false)
    private BigDecimal grossPay;

    @Column(name = "gpf_subscription", precision = 15, scale = 2)
    private BigDecimal gpfSubscription;
    @Column(name = "gis", precision = 15, scale = 2)
    private BigDecimal gis;
    @Column(name = "ptax", precision = 15, scale = 2)
    private BigDecimal ptax;
    @Column(name = "total_deduction", precision = 15, scale = 2, nullable = false)
    private BigDecimal totalDeduction;
    @Column(name = "net_amount", precision = 15, scale = 2, nullable = false)
    private BigDecimal netAmount;

    @Column(length = 1000)
    private String remarks;

    @CreationTimestamp @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
    @UpdateTimestamp @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
