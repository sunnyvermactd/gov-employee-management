package com.gov.ems.repository;
import com.gov.ems.entity.EmployeeChangeRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface EmployeeChangeRequestRepository extends JpaRepository<EmployeeChangeRequest,Long> {
    List<EmployeeChangeRequest> findByStatusAndOfficeTypeIgnoreCaseAndOfficeNameIgnoreCaseOrderByCreatedAtAsc(String status,String officeType,String officeName);
    List<EmployeeChangeRequest> findByStatusOrderByCreatedAtAsc(String status);
    List<EmployeeChangeRequest> findAllByOrderByCreatedAtDesc();
    List<EmployeeChangeRequest> findAllByOfficeTypeIgnoreCaseAndOfficeNameIgnoreCaseOrderByCreatedAtDesc(String officeType, String officeName);
    java.util.Optional<EmployeeChangeRequest> findFirstByEmployeeIdAndStatusOrderByCreatedAtDesc(Long employeeId, String status);
}
