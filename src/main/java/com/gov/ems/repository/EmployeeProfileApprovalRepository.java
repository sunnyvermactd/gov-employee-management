package com.gov.ems.repository;

import com.gov.ems.common.enums.ApprovalStatus;
import com.gov.ems.entity.EmployeeProfileApproval;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

@Repository
public interface EmployeeProfileApprovalRepository extends JpaRepository<EmployeeProfileApproval, Long> {
    Optional<EmployeeProfileApproval> findByEmployeeProfileId(Long employeeProfileId);
    List<EmployeeProfileApproval> findByStatus(ApprovalStatus status);
    List<EmployeeProfileApproval> findAllByOrderByCreatedAtDesc();
    long countByStatus(ApprovalStatus status);

    @Query("select a from EmployeeProfileApproval a where a.status = :status and lower(a.employeeProfile.officeType) = lower(:officeType) and lower(a.employeeProfile.officeName) = lower(:officeName) order by a.createdAt asc")
    List<EmployeeProfileApproval> findPendingByOffice(@Param("status") ApprovalStatus status, @Param("officeType") String officeType, @Param("officeName") String officeName);
}
