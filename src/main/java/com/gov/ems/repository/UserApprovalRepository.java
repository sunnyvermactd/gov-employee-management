package com.gov.ems.repository;

import com.gov.ems.common.enums.ApprovalStatus;
import com.gov.ems.entity.UserApproval;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserApprovalRepository extends JpaRepository<UserApproval, Long> {
    Optional<UserApproval> findByUserId(Long userId);
    List<UserApproval> findByStatus(ApprovalStatus status);
    List<UserApproval> findByStatusNotOrderBySubmittedAtDesc(ApprovalStatus status);
}
