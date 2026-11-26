package com.gov.ems.entity;
import jakarta.persistence.*; import lombok.*; import java.time.*; import java.math.BigDecimal;
@Entity @Table(name="employee_leave") @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeLeave {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="employee_id",nullable=false) private EmployeeProfile employee;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="leave_type_id",nullable=false) private LeaveType leaveType;
 @Column(name="from_date",nullable=false) private LocalDate fromDate; @Column(name="to_date",nullable=false) private LocalDate toDate;
 @Column(name="number_of_days",nullable=false) private BigDecimal numberOfDays;
 @Column(name="day_type", nullable=false, length=12) @Builder.Default private String dayType="FULL_DAY";
 @Column(name="half_session", length=12) private String halfSession; @Column(length=1000) private String reason;
 @Column(nullable=false,length=20) @Builder.Default private String status="PENDING";
 @Column(name="applied_date",nullable=false) @Builder.Default private LocalDateTime appliedDate=LocalDateTime.now();
 @Column(name="approved_rejected_date") private LocalDateTime approvedRejectedDate;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="approved_rejected_by") private AppUser approvedRejectedBy;
 @Column(length=1000) private String remarks; @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="created_by") private AppUser createdBy; @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="updated_by") private AppUser updatedBy;
 @Column(name="created_at",nullable=false) @Builder.Default private LocalDateTime createdAt=LocalDateTime.now(); @Column(name="updated_at",nullable=false) @Builder.Default private LocalDateTime updatedAt=LocalDateTime.now();
}
