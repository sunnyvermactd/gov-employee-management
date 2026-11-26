package com.gov.ems.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;

import com.gov.ems.entity.EmployeeTransfer;

public interface EmployeeTransferRepository extends JpaRepository<EmployeeTransfer, Long> {
	Optional<EmployeeTransfer> findById(Long id);

	// Lock pending decisions to prevent two reviewers approving/reverting the same request simultaneously.
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select t from EmployeeTransfer t where t.id = :id")
	Optional<EmployeeTransfer> findForDecision(@Param("id") Long id);

	List<EmployeeTransfer> findByStatusOrderByCreatedAtDesc(String status);

	List<EmployeeTransfer> findByStatusAndOfficeTypeIgnoreCaseAndOfficeNameIgnoreCaseOrderByCreatedAtAsc(String status,
			String officeType, String officeName);

	List<EmployeeTransfer> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);

	List<EmployeeTransfer> findByMakerIdOrderByCreatedAtDesc(Long makerId);

	List<EmployeeTransfer> findByOfficeTypeIgnoreCaseAndOfficeNameIgnoreCaseOrderByCreatedAtDesc(String officeType,
			String officeName);

	List<EmployeeTransfer> findByStatusAndDecidedAtGreaterThanEqualOrderByDecidedAtDesc(String status,
			java.time.LocalDateTime from);

	List<EmployeeTransfer> findByStatusAndOfficeTypeIgnoreCaseAndOfficeNameIgnoreCaseAndDecidedAtGreaterThanEqualOrderByDecidedAtDesc(
			String status, String officeType, String officeName, java.time.LocalDateTime from);

	boolean existsByEmployeeIdAndStatus(Long employeeId, String status);

    // The highest generated transfer ID is the newest request. Status updates do
    // not create a new ID, so a pending request becomes APPROVED/REVERTED in place.
    // Apply the current user's scope OUTSIDE the subquery: an older request sent
    // to this office must never reappear after a newer request to another office.
    @Query("""
            select t from EmployeeTransfer t
            where not exists (
                select newer.id from EmployeeTransfer newer
                where newer.employee.id = t.employee.id and newer.id > t.id
            )
            order by t.id desc
            """)
    List<EmployeeTransfer> findLatestPerEmployee();

    @Query("""
            select t from EmployeeTransfer t
            where t.maker.id = :makerId
              and not exists (
                  select newer.id from EmployeeTransfer newer
                  where newer.employee.id = t.employee.id and newer.id > t.id
              )
            order by t.id desc
            """)
    List<EmployeeTransfer> findLatestByMaker(@Param("makerId") Long makerId);

    @Query("""
            select t from EmployeeTransfer t
            where lower(t.officeType) = lower(:officeType)
              and lower(t.officeName) = lower(:officeName)
              and not exists (
                  select newer.id from EmployeeTransfer newer
                  where newer.employee.id = t.employee.id and newer.id > t.id
              )
            order by t.id desc
            """)
    List<EmployeeTransfer> findLatestByDestinationOffice(@Param("officeType") String officeType,
            @Param("officeName") String officeName);

    @Query("""
            select t from EmployeeTransfer t
            where t.status = :status
              and not exists (
                  select newer.id from EmployeeTransfer newer
                  where newer.employee.id = t.employee.id and newer.id > t.id
              )
            order by t.id desc
            """)
    List<EmployeeTransfer> findLatestByStatus(@Param("status") String status);

    @Query("""
            select t from EmployeeTransfer t
            where t.status = :status
              and lower(t.officeType) = lower(:officeType)
              and lower(t.officeName) = lower(:officeName)
              and not exists (
                  select newer.id from EmployeeTransfer newer
                  where newer.employee.id = t.employee.id and newer.id > t.id
              )
            order by t.id desc
            """)
    List<EmployeeTransfer> findLatestByStatusAndDestinationOffice(@Param("status") String status,
            @Param("officeType") String officeType, @Param("officeName") String officeName);

    @Query("""
            select t from EmployeeTransfer t
            where t.status = 'APPROVED' and t.decidedAt >= :since
              and not exists (
                  select newer.id from EmployeeTransfer newer
                  where newer.employee.id = t.employee.id and newer.id > t.id
              )
            order by t.decidedAt desc, t.id desc
            """)
    List<EmployeeTransfer> findLatestApprovedSince(@Param("since") java.time.LocalDateTime since);

    @Query("""
            select t from EmployeeTransfer t
            where t.status = 'APPROVED' and t.decidedAt >= :since
              and lower(t.officeType) = lower(:officeType)
              and lower(t.officeName) = lower(:officeName)
              and not exists (
                  select newer.id from EmployeeTransfer newer
                  where newer.employee.id = t.employee.id and newer.id > t.id
              )
            order by t.decidedAt desc, t.id desc
            """)
    List<EmployeeTransfer> findLatestApprovedSinceByDestinationOffice(
            @Param("since") java.time.LocalDateTime since,
            @Param("officeType") String officeType, @Param("officeName") String officeName);

    // An APPROVED record is only informational; it does not block future transfers.
    // An employee may have one pending transfer at a time.
    @Query("""
            select distinct t.employee.id from EmployeeTransfer t
            where t.status = 'APPROVED' and t.employee.id in :employeeIds
            """)
    List<Long> findApprovedEmployeeIds(@Param("employeeIds") java.util.Collection<Long> employeeIds);

    @Query("""
            select distinct t.employee.id from EmployeeTransfer t
            where t.status = 'PENDING' and t.employee.id in :employeeIds
            """)
    List<Long> findPendingEmployeeIds(@Param("employeeIds") java.util.Collection<Long> employeeIds);

    Optional<EmployeeTransfer> findFirstByEmployeeIdOrderByIdDesc(Long employeeId);

	@Query("select t from EmployeeTransfer t where t.employee.id=:employeeId and t.status='PENDING'")
	Optional<EmployeeTransfer> findPendingByEmployeeId(@Param("employeeId") Long employeeId);

	List<EmployeeTransfer> findByStatusAndOfficeTypeIgnoreCaseAndOfficeNameIgnoreCaseOrderByCreatedAtDesc(String string,
			String officeType, String officeName);
}