package com.gov.ems.service;

import com.gov.ems.auth.entity.AuthAuditEvent;
import com.gov.ems.auth.repository.AuthAuditEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthAuditService {
    private final AuthAuditEventRepository repository;

    public void log(Long accountId, String email, String eventType, String ip, String userAgent,
                    String status, String reason, String correlationId) {
        try {
            repository.save(AuthAuditEvent.builder().accountId(accountId).email(email).eventType(eventType)
                    .ipAddress(ip).userAgent(userAgent).status(status).reason(reason).correlationId(correlationId).build());
        } catch (Exception ignored) {
            // Authentication must not fail because audit persistence is temporarily unavailable.
        }
    }
}
