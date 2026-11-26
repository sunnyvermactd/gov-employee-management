package com.gov.ems.repository;
import com.gov.ems.entity.EmployeeLeave;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.*;
public interface EmployeeLeaveRepository extends JpaRepository<EmployeeLeave,Long> {
 List<EmployeeLeave> findByEmployeeIdOrderByFromDateDesc(Long employeeId);
 List<EmployeeLeave> findByStatusOrderByAppliedDateAsc(String status);
 @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select l from EmployeeLeave l where l.id=:id")
 Optional<EmployeeLeave> lockById(@Param("id") Long id);
 @Query("select count(l) from EmployeeLeave l where l.employee.id=:employeeId and l.status in ('PENDING','APPROVED') and l.fromDate<=:toDate and l.toDate>=:fromDate and (:dayType='FULL_DAY' or l.dayType='FULL_DAY' or l.halfSession=:halfSession)")
 long countOverlap(@Param("employeeId") Long employeeId,@Param("fromDate") LocalDate fromDate,@Param("toDate") LocalDate toDate,@Param("dayType") String dayType,@Param("halfSession") String halfSession);
 @Query("select coalesce(sum(l.numberOfDays),0) from EmployeeLeave l where l.employee.id=:employeeId and l.leaveType.id=:typeId and l.status='PENDING'")
 BigDecimal pendingDays(@Param("employeeId") Long employeeId,@Param("typeId") Long typeId);
}
