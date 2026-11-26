package com.gov.ems.master.repository;
import com.gov.ems.master.entity.AccountTypeMaster;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface AccountTypeMasterRepository extends JpaRepository<AccountTypeMaster,Long> { List<AccountTypeMaster> findByActiveTrueOrderByDisplayOrderAscNameAsc(); Optional<AccountTypeMaster> findByRoleCodeAndActiveTrue(String roleCode); Optional<AccountTypeMaster> findByCodeAndActiveTrue(String code); }
