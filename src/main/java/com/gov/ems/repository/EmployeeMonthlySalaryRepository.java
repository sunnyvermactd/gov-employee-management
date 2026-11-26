package com.gov.ems.repository;

import com.gov.ems.entity.EmployeeMonthlySalary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDate;
import java.util.Optional;

public interface EmployeeMonthlySalaryRepository extends JpaRepository<EmployeeMonthlySalary, Long>, JpaSpecificationExecutor<EmployeeMonthlySalary> {
    Optional<EmployeeMonthlySalary> findByEmployeeIdAndSalaryPeriod(Long employeeId, LocalDate salaryPeriod);
    Page<EmployeeMonthlySalary> findByEmployeeIdOrderBySalaryPeriodDesc(Long employeeId, Pageable pageable);
}
