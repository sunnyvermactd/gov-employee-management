package com.gov.ems.repository;

import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.entity.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AppUserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByEmail(String email);
    boolean existsByEmail(String email);
    boolean existsByMobileNo(String mobileNo);
    
    boolean existsByDepartmentIdAndRoleRoleCodeAndEnabledTrue(Long departmentId, RoleCode roleCode);
    
    Optional<AppUser> findByDepartmentIdAndRoleRoleCodeAndEnabledTrue(Long departmentId, RoleCode roleCode);
}
