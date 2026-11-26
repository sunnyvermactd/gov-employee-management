package com.gov.ems.auth.repository;

import com.gov.ems.auth.entity.AuthAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface AuthAccountRepository extends JpaRepository<AuthAccount, Long> {
    Optional<AuthAccount> findByEmailIgnoreCase(String email);
    Optional<AuthAccount> findByMobileNo(String mobileNo);
    Optional<AuthAccount> findByEmployeeUserId(Long employeeUserId);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByMobileNo(String mobileNo);
}
