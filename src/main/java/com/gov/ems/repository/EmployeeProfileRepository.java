package com.gov.ems.repository;

import com.gov.ems.common.enums.EmploymentStatus;
import com.gov.ems.entity.EmployeeProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EmployeeProfileRepository extends JpaRepository<EmployeeProfile, Long> {

    Optional<EmployeeProfile> findByEmployeeCode(String employeeCode);
    boolean existsByEmployeeCode(String employeeCode);
    boolean existsByEmail(String email);
    boolean existsByMobileNo(String mobileNo);

    // Department Isolation Queries
    Page<EmployeeProfile> findByDepartmentId(Long departmentId, Pageable pageable);

    @Query("SELECT e FROM EmployeeProfile e WHERE e.department.id = :departmentId AND " +
           "(LOWER(e.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(e.employeeCode) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(e.designation) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(e.email) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    Page<EmployeeProfile> searchByDepartmentAndKeyword(@Param("departmentId") Long departmentId,
                                                        @Param("keyword") String keyword,
                                                        Pageable pageable);

    @Query("SELECT e FROM EmployeeProfile e WHERE " +
           "LOWER(e.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(e.employeeCode) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(e.designation) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(e.email) LIKE LOWER(CONCAT('%', :keyword, '%'))")
    Page<EmployeeProfile> searchAllByKeyword(@Param("keyword") String keyword, Pageable pageable);

    // Dashboard Statistics
    long countByDepartmentId(Long departmentId);
    long countByDepartmentIdAndEmploymentStatus(Long departmentId, EmploymentStatus status);
    List<EmployeeProfile> findTop5ByDepartmentIdOrderByCreatedAtDesc(Long departmentId);
    List<EmployeeProfile> findTop5ByOrderByCreatedAtDesc();

    long countByEmploymentStatus(EmploymentStatus status);
}
