package com.gov.ems.repository;

import com.gov.ems.common.enums.EmploymentStatus;
import com.gov.ems.entity.EmployeeProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.time.LocalDate;

@Repository
public interface EmployeeProfileRepository extends JpaRepository<EmployeeProfile, Long>, JpaSpecificationExecutor<EmployeeProfile> {

    Optional<EmployeeProfile> findByEmployeeCode(String employeeCode);
    List<EmployeeProfile> findByFullNameIgnoreCase(String fullName);

    @Query(value = "SELECT * FROM employee_profiles WHERE regexp_replace(lower(trim(full_name)), '\\s+', ' ', 'g') = regexp_replace(lower(trim(:fullName)), '\\s+', ' ', 'g')", nativeQuery = true)
    List<EmployeeProfile> findByNormalizedFullName(@Param("fullName") String fullName);
    boolean existsByEmployeeCode(String employeeCode);
  //  boolean existsByEmail(String email);
  //  boolean existsByMobileNo(String mobileNo);
    boolean existsByPanNumber(String panNumber);
    boolean existsByGpfNumber(String gpfNumber);
    boolean existsByPranNumber(String pranNumber);

    // Office scope queries. 

    /**
     * Transfer search is intentionally global by employee code/name.
     * TRIM + LOWER handles case differences and accidental spaces in stored data.
     * Employees with an existing pending transfer are excluded.
     */
    @Query("""
        SELECT e
        FROM EmployeeProfile e
        WHERE (
            LOWER(TRIM(COALESCE(e.employeeCode, ''))) LIKE LOWER(CONCAT('%', TRIM(:keyword), '%'))
            OR LOWER(TRIM(COALESCE(e.fullName, ''))) LIKE LOWER(CONCAT('%', TRIM(:keyword), '%'))
        )
        AND NOT EXISTS (
            SELECT t.id
            FROM EmployeeTransfer t
            WHERE t.employee.id = e.id
              AND UPPER(TRIM(COALESCE(t.status, ''))) = 'PENDING'
        )
        ORDER BY e.fullName ASC
        """)
    List<EmployeeProfile> searchTransferCandidatesGlobal(@Param("keyword") String keyword);

    @Query("SELECT e FROM EmployeeProfile e WHERE LOWER(e.officeType) = LOWER(:officeType) AND LOWER(e.officeName) = LOWER(:officeName)")
    Page<EmployeeProfile> findByOfficeScope(@Param("officeType") String officeType, @Param("officeName") String officeName, Pageable pageable);

    @Query("SELECT e FROM EmployeeProfile e WHERE LOWER(e.officeType) = LOWER(:officeType) AND LOWER(e.officeName) = LOWER(:officeName) AND " +
           "(LOWER(e.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(e.employeeCode) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(e.designation) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(e.email) LIKE LOWER(CONCAT('%', :keyword, '%')))" )
    Page<EmployeeProfile> searchByOfficeScopeAndKeyword(@Param("officeType") String officeType, @Param("officeName") String officeName, @Param("keyword") String keyword, Pageable pageable);

    long countByOfficeTypeIgnoreCaseAndOfficeNameIgnoreCase(String officeType, String officeName);
    long countByOfficeTypeIgnoreCaseAndOfficeNameIgnoreCaseAndEmploymentStatus(String officeType, String officeName, EmploymentStatus status);
    List<EmployeeProfile> findTop5ByOfficeTypeIgnoreCaseAndOfficeNameIgnoreCaseOrderByCreatedAtDesc(String officeType, String officeName);

    @Query("SELECT e FROM EmployeeProfile e WHERE " +
           "LOWER(e.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(e.employeeCode) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(e.designation) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(e.email) LIKE LOWER(CONCAT('%', :keyword, '%'))")
    Page<EmployeeProfile> searchAllByKeyword(@Param("keyword") String keyword, Pageable pageable);

    // Dashboard Statistics
    List<EmployeeProfile> findTop5ByOrderByCreatedAtDesc();

    @Query("SELECT e FROM EmployeeProfile e WHERE LOWER(e.officeType)=LOWER(:officeType) AND LOWER(e.officeName)=LOWER(:officeName) AND " +
           "(:keyword IS NULL OR :keyword='' OR LOWER(e.fullName) LIKE LOWER(CONCAT('%',:keyword,'%')) OR LOWER(e.employeeCode) LIKE LOWER(CONCAT('%',:keyword,'%'))) AND " +
           "NOT EXISTS (SELECT t.id FROM EmployeeTransfer t WHERE t.employee.id=e.id AND t.status='PENDING') ORDER BY e.fullName ASC")
    List<EmployeeProfile> searchTransferCandidates(@Param("officeType") String officeType,@Param("officeName") String officeName,@Param("keyword") String keyword);

    long countByEmploymentStatus(EmploymentStatus status);

    List<EmployeeProfile> findByRetirementDateGreaterThanEqualAndRetirementDateLessThan(LocalDate from, LocalDate to);



    long countByRetirementDateBetween(LocalDate from, LocalDate to);

    long countByRetirementDateGreaterThanEqual(LocalDate from);

}
