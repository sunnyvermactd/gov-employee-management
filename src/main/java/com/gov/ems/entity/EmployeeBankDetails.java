package com.gov.ems.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import java.time.LocalDateTime;

@Entity
@Table(name="employee_bank_details", uniqueConstraints=@UniqueConstraint(name="uk_bank_employee", columnNames="employee_id"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeBankDetails {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @OneToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="employee_id", nullable=false, unique=true) private EmployeeProfile employee;
    @Column(name="account_number", nullable=false, length=50) private String accountNumber;
    @Column(name="ifsc_code", nullable=false, length=11) private String ifscCode;
    @Column(name="branch_name", nullable=false, length=200) private String branchName;
    @CreationTimestamp @Column(name="created_at", updatable=false) private LocalDateTime createdAt;
    @UpdateTimestamp @Column(name="updated_at") private LocalDateTime updatedAt;
}
