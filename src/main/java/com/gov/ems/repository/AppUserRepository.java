package com.gov.ems.repository;

import com.gov.ems.common.enums.RoleCode;
import com.gov.ems.entity.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AppUserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByEmail(String email);
    Optional<AppUser> findByEmailIgnoreCase(String email);
    boolean existsByEmail(String email);
    boolean existsByMobileNo(String mobileNo);
    
    boolean existsByOfficeTypeIgnoreCaseAndOfficeNameIgnoreCaseAndRoleRoleCodeAndEnabledTrue(String officeType, String officeName, RoleCode roleCode);
    boolean existsByOfficeTypeIgnoreCaseAndOfficeNameIgnoreCaseAndRoleRoleCodeAndEnabledTrueAndIdNot(String officeType, String officeName, RoleCode roleCode, Long id);
	Optional<AppUser> findByMobileNo(String value);
    Optional<AppUser> findByEmployeeCode(String employeeCode);
}
