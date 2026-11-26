package com.gov.ems.repository;
import com.gov.ems.entity.EmployeeLeaveBalance;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.*;
public interface EmployeeLeaveBalanceRepository extends JpaRepository<EmployeeLeaveBalance,Long> {
 List<EmployeeLeaveBalance> findByEmployeeId(Long employeeId);
 @Lock(LockModeType.PESSIMISTIC_WRITE)
 @Query("select b from EmployeeLeaveBalance b where b.employee.id=:employeeId and b.leaveType.id=:typeId")
 Optional<EmployeeLeaveBalance> lockBalance(@Param("employeeId") Long employeeId,@Param("typeId") Long typeId);
}
