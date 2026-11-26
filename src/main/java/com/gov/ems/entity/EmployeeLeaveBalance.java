package com.gov.ems.entity;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.math.BigDecimal;
@Entity @Table(name="employee_leave_balance", uniqueConstraints=@UniqueConstraint(name="uk_emp_leave_balance",columnNames={"employee_id","leave_type_id"}))
@Getter @Setter @NoArgsConstructor public class EmployeeLeaveBalance {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="employee_id",nullable=false) private EmployeeProfile employee;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="leave_type_id",nullable=false) private LeaveType leaveType;
 @Column(name="available_days",nullable=false) private BigDecimal availableDays=BigDecimal.ZERO;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="updated_by") private AppUser updatedBy;
 @Column(name="updated_at",nullable=false) private LocalDateTime updatedAt=LocalDateTime.now();
}
