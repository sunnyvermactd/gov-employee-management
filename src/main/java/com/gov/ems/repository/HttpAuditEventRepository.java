package com.gov.ems.repository;

import com.gov.ems.entity.HttpAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface HttpAuditEventRepository extends JpaRepository<HttpAuditEvent, Long>, JpaSpecificationExecutor<HttpAuditEvent> { }
