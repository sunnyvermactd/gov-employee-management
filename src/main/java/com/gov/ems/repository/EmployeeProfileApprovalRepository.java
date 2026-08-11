package com.gov.ems.repository;

import com.gov.ems.common.enums.ApprovalStatus;
import com.gov.ems.entity.EmployeeProfileApproval;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EmployeeProfileApprovalRepository extends JpaRepository<EmployeeProfileApproval, Long> {
    Optional<EmployeeProfileApproval> findByEmployeeProfileId(Long employeeProfileId);
    List<EmployeeProfileApproval> findByStatus(ApprovalStatus status);
}
