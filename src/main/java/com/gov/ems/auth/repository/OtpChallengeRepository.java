package com.gov.ems.auth.repository;

import com.gov.ems.auth.entity.OtpChallenge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import java.util.Optional;

public interface OtpChallengeRepository extends JpaRepository<OtpChallenge, Long> {
    Optional<OtpChallenge> findTopByAccountIdAndPurposeOrderByGeneratedAtDesc(Long accountId, String purpose);

    // Prevent older codes and resend limits leaking into a fresh application.
    @Transactional("authTransactionManager")
    @Modifying
    @Query("delete from OtpChallenge o where o.accountId = :accountId")
    int deleteAllByAccountIdForReapplication(@Param("accountId") Long accountId);
}
