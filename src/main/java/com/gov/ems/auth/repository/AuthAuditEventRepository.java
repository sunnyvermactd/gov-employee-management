package com.gov.ems.auth.repository;

import com.gov.ems.auth.entity.AuthAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface AuthAuditEventRepository extends JpaRepository<AuthAuditEvent, Long>, JpaSpecificationExecutor<AuthAuditEvent> { }
