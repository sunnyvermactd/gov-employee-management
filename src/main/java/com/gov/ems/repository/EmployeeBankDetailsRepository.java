package com.gov.ems.repository;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.gov.ems.entity.EmployeeBankDetails;
public interface EmployeeBankDetailsRepository extends JpaRepository<EmployeeBankDetails, Long> {
    Optional<EmployeeBankDetails> findByEmployeeId(Long employeeId);
}
