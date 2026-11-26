package com.gov.ems.entity;
import jakarta.persistence.*; import lombok.*; import org.hibernate.annotations.CreationTimestamp; import org.hibernate.annotations.UpdateTimestamp; import java.math.BigDecimal; import java.time.*;
@Entity @Table(name="employee_salaries", indexes={@Index(name="idx_salary_employee", columnList="employee_id"),@Index(name="idx_salary_effective", columnList="effective_from,effective_to")})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeSalary implements com.gov.ems.validation.DateRangeRecord {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="employee_id", nullable=false) private EmployeeProfile employee;
 @Column(name="basic_pay", precision=15, scale=2, nullable=false) private BigDecimal basicPay;
 @Column(name="grade_pay", precision=15, scale=2) private BigDecimal gradePay;
 @Column(name="effective_from", nullable=false) private LocalDate effectiveFrom;
 @Column(name="effective_to") private LocalDate effectiveTo;
 @Column(name="pay_scale", length=100) private String payScale;
 @Column(name="pay_level", length=50) private String payLevel;
 @Column(length=1000) private String remarks;
 @CreationTimestamp @Column(name="created_at", updatable=false) private LocalDateTime createdAt;
 @UpdateTimestamp @Column(name="updated_at") private LocalDateTime updatedAt;

 @Override public LocalDate getStartDate(){ return effectiveFrom; }
 @Override public LocalDate getEndDate(){ return effectiveTo; }
}
