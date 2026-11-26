package com.gov.ems.entity;
import jakarta.persistence.*; import lombok.*; import org.hibernate.annotations.CreationTimestamp; import org.hibernate.annotations.UpdateTimestamp; import java.time.*; import java.math.BigDecimal;
@Entity @Table(name="employee_qualifications", indexes=@Index(name="idx_qualification_employee", columnList="employee_id"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeQualification implements com.gov.ems.validation.DateRangeRecord {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="employee_id", nullable=false) private EmployeeProfile employee;
 @Column(name="qualification_name", nullable=false, length=1000) private String qualificationName;
 @Column(name="qualification_type", length=1000) private String qualificationType;
 @Column(length=1000) private String specialization;
 @Column(name="board_university", length=1000) private String boardUniversity;
 @Column(name="passing_year") private Integer passingYear;
 @Column(name="start_date") private LocalDate startDate;
 @Column(name="end_date") private LocalDate endDate;
 @Column(precision=5, scale=2) private BigDecimal percentage;
 @Column(length=1000) private String grade;
 @Column(name="roll_number", length=1000) private String rollNumber;
 @CreationTimestamp @Column(name="created_at", updatable=false) private LocalDateTime createdAt;
 @UpdateTimestamp @Column(name="updated_at") private LocalDateTime updatedAt;
 @Override public LocalDate getStartDate(){ return startDate; }
 @Override public LocalDate getEndDate(){ return endDate; }
}
