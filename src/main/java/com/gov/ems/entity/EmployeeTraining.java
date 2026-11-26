package com.gov.ems.entity;
import jakarta.persistence.*; import lombok.*; import org.hibernate.annotations.CreationTimestamp; import org.hibernate.annotations.UpdateTimestamp; import java.time.*;
@Entity @Table(name="employee_trainings", indexes=@Index(name="idx_training_employee", columnList="employee_id"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeTraining implements com.gov.ems.validation.DateRangeRecord {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="employee_id", nullable=false) private EmployeeProfile employee;
 @Column(name="training_name", nullable=false, length=1000) private String trainingName;
 @Column(name="training_type", length=1000) private String trainingType;
 @Column(name="training_institute", length=1000) private String trainingInstitute;
 @Column(name="from_date") private LocalDate fromDate;
 @Column(name="to_date") private LocalDate toDate;
 @Column(name="certificate_number", length=1000) private String certificateNumber;
 @Column(length=1000) private String remarks;
 @CreationTimestamp @Column(name="created_at", updatable=false) private LocalDateTime createdAt;
 @UpdateTimestamp @Column(name="updated_at") private LocalDateTime updatedAt;

 @Override public LocalDate getStartDate(){ return fromDate; }
 @Override public LocalDate getEndDate(){ return toDate; }
}
