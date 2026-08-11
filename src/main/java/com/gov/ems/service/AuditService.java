package com.gov.ems.service;

import com.gov.ems.common.enums.AuditAction;
import com.gov.ems.entity.AuditLog;
import com.gov.ems.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    @Value("${ems.audit.enabled:true}")
    private boolean auditEnabled;

    @Transactional
    public void logAction(String module, Long entityId, AuditAction action, String performedBy, String oldValue, String newValue, String description) {
        if (!auditEnabled) return;

        try {
            AuditLog auditLog = AuditLog.builder()
                    .module(module)
                    .entityId(entityId)
                    .action(action)
                    .performedBy(performedBy != null ? performedBy : "SYSTEM")
                    .oldValue(oldValue)
                    .newValue(newValue)
                    .description(description)
                    .build();

            auditLogRepository.save(auditLog);
            log.info("Audit Logged: module={}, action={}, performedBy={}", module, action, performedBy);
        } catch (Exception e) {
            log.error("Failed to save audit log: {}", e.getMessage());
        }
    }
}
