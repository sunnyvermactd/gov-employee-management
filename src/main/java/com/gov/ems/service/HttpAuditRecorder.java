package com.gov.ems.service;

import com.gov.ems.entity.HttpAuditEvent;
import com.gov.ems.repository.HttpAuditEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class HttpAuditRecorder {
    private final HttpAuditEventRepository repository;

    /** Separate transaction: a failure in the audit recorder must not roll back the business request. */
    @Transactional(transactionManager = "transactionManager", propagation = Propagation.REQUIRES_NEW)
    public void record(String method, String path, int status, String actor, String ip,
                       String agent, String correlationId, long durationMs) {
        HttpAuditEvent event = new HttpAuditEvent();
        event.setHttpMethod(limit(method, 10));
        event.setRequestPath(limit(path, 500));
        event.setResponseStatus(status);
        event.setPerformedBy(limit(actor, 150));
        event.setIpAddress(limit(ip, 100));
        event.setUserAgent(limit(agent, 500));
        event.setCorrelationId(limit(correlationId, 100));
        event.setDurationMs(durationMs);
        repository.save(event);
    }

    private static String limit(String text, int maximum) {
        if (text == null) return null;
        String sanitized = text.replaceAll("[\\r\\n\\t]", " ");
        return sanitized.length() <= maximum ? sanitized : sanitized.substring(0, maximum);
    }
}
