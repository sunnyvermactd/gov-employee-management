package com.gov.ems.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gov.ems.common.enums.AuditAction;
import com.gov.ems.entity.AuditLog;
import com.gov.ems.repository.AuditLogRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class AuditService {

	private final AuditLogRepository auditLogRepository;

	@Value("${ems.audit.enabled:true}")
	private boolean auditEnabled;

	@Transactional(readOnly = true)
	public List<AuditLog> getEntityHistory(Long entityId) {
		return auditLogRepository.findTop100ByEntityIdOrderByCreatedAtDesc(entityId);
	}

	@Transactional
	public void logAction(String module, Long entityId, AuditAction action, String performedBy, String oldValue,
			String newValue, String description) {
		if (!auditEnabled)
			return;

		AuditLog auditLog = AuditLog.builder().module(module).entityId(entityId).action(action)
				.performedBy(performedBy != null ? performedBy : "SYSTEM").oldValue(oldValue).newValue(newValue)
				.description(description).build();

		try {
			// Flush now so a database constraint violation is reported here.
			// Do NOT swallow persistence errors in a @Transactional method:
			// they mark the surrounding transaction rollback-only and lead to a
			// misleading UnexpectedRollbackException at commit.
			auditLogRepository.saveAndFlush(auditLog);
			log.info("Audit Logged: module={}, action={}, performedBy={}", module, action, performedBy);
		} catch (RuntimeException e) {
			log.error("Audit insert failed; rolling back the enclosing operation. module={}, action={}, entityId={}",
					module, action, entityId, e);
			throw e;
		}
	}
}
