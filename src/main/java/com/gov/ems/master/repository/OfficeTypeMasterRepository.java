package com.gov.ems.master.repository;
import com.gov.ems.master.entity.OfficeTypeMaster;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface OfficeTypeMasterRepository extends JpaRepository<OfficeTypeMaster,Long> { List<OfficeTypeMaster> findByActiveTrueOrderByDisplayOrderAscNameAsc(); Optional<OfficeTypeMaster> findByCodeAndActiveTrue(String code); }
