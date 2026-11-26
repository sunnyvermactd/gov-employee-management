package com.gov.ems.master.repository;
import com.gov.ems.master.entity.DepartmentDesignation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List; import java.util.Optional;
public interface DepartmentDesignationRepository extends JpaRepository<DepartmentDesignation,Long>{
 List<DepartmentDesignation> findByActiveTrueOrderByDisplayOrderAscNameAsc();
 Optional<DepartmentDesignation> findByNameAndActiveTrue(String name);
 Optional<DepartmentDesignation> findByCodeAndActiveTrue(String code);
}
