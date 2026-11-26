package com.gov.ems.service;

import com.gov.ems.auth.entity.AuthAuditEvent;
import com.gov.ems.auth.repository.AuthAuditEventRepository;
import com.gov.ems.common.enums.AuditAction;
import com.gov.ems.entity.AuditLog;
import com.gov.ems.entity.HttpAuditEvent;
import com.gov.ems.repository.AuditLogRepository;
import com.gov.ems.repository.HttpAuditEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AdminAuditHistoryServiceTest {
    @Mock AuditLogRepository app;
    @Mock AuthAuditEventRepository auth;
    @Mock HttpAuditEventRepository http;
    private AdminAuditHistoryService service;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);
        service = new AdminAuditHistoryService(app, auth, http);
    }

    @SuppressWarnings("unchecked")
    @Test
    void mergesThreeAuditSourcesNewestFirstAndRetainsDetails() {
        AuditLog a = new AuditLog();
        a.setId(11L); a.setAction(AuditAction.PROFILE_UPDATED); a.setModule("EMPLOYEE");
        a.setPerformedBy("creator@ems.in"); a.setCreatedAt(LocalDateTime.of(2026, 11, 18, 10, 0));
        AuthAuditEvent b = AuthAuditEvent.builder().id(12L).eventType("LOGIN_FAILED")
                .email("employee@ems.in").status("FAILED")
                .createdAt(LocalDateTime.of(2026, 11, 19, 10, 0)).build();
        HttpAuditEvent c = new HttpAuditEvent();
        c.setId(13L); c.setHttpMethod("POST"); c.setResponseStatus(200);
        c.setPerformedBy("admin@ems.in"); c.setRequestPath("/employees/7");
        c.setCreatedAt(LocalDateTime.of(2026, 11, 19, 9, 0));
        when(app.count(any(Specification.class))).thenReturn(1L);
        when(auth.count(any(Specification.class))).thenReturn(1L);
        when(http.count(any(Specification.class))).thenReturn(1L);
        when(app.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(a)));
        when(auth.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(b)));
        when(http.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(c)));
        var result = service.search(new AdminAuditHistoryService.Filter("ALL", "", "", "", "", "", null, null, null), 0, 25);
        assertEquals(3, result.getTotal());
        assertEquals(List.of("AUTHENTICATION", "REQUEST", "APPLICATION"),
                result.getRecords().stream().map(AdminAuditHistoryService.Row::getSource).toList());
        assertEquals("LOGIN_FAILED", result.getRecords().getFirst().getAction());
        assertEquals("creator@ems.in", result.getRecords().getLast().getPerformedBy());
    }

    @SuppressWarnings("unchecked")
    @Test
    void sourceSelectionDoesNotReadOtherAuditDatabases() {
        AuditLog a = new AuditLog();
        a.setId(1L); a.setAction(AuditAction.PROFILE_CREATED);
        when(app.count(any(Specification.class))).thenReturn(1L);
        when(app.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(a)));
        var result = service.search(new AdminAuditHistoryService.Filter("APPLICATION", "", "", "", "", "", null, null, null), 0, 25);
        assertEquals(1, result.getRecords().size());
        verifyNoInteractions(auth, http);
    }

    @SuppressWarnings("unchecked")
    @Test
    void identityAuditPayloadIsHidden() {
        AuditLog a = new AuditLog();
        a.setId(2L); a.setAction(AuditAction.EMPLOYEE_UPDATED);
        a.setModule("EMPLOYEE_IDENTITY"); a.setNewValue("GPF=999999999");
        when(app.count(any(Specification.class))).thenReturn(1L);
        when(app.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(a)));
        var result = service.search(new AdminAuditHistoryService.Filter("APPLICATION", "", "", "", "", "", null, null, null), 0, 25);
        assertEquals("[IDENTITY VALUES REDACTED]", result.getRecords().getFirst().getNewValue());
    }
}
