package com.gov.ems.config;

import com.gov.ems.service.HttpAuditRecorder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class BusinessRequestAuditInterceptorTest {
    @Test
    void recordsBusinessRequestsWithoutQueryParametersOrRequestBody() throws Exception {
        var recorder = mock(HttpAuditRecorder.class);
        var interceptor = new BusinessRequestAuditInterceptor(recorder);
        var request = new MockHttpServletRequest("POST", "/employees/7/profile/qualifications");
        request.setQueryString("token=private-token");
        request.addParameter("password", "secret");
        request.setAttribute(RequestCorrelationFilter.CORRELATION_ID, "xyz");
        var response = new MockHttpServletResponse();
        assertTrue(interceptor.preHandle(request, response, new Object()));
        interceptor.afterCompletion(request, response, new Object(), null);
        verify(recorder).record(eq("POST"), eq("/employees/7/profile/qualifications"), eq(200),
                anyString(), anyString(), nullable(String.class), eq("xyz"), anyLong());
    }

    @Test
    void excludesStaticFilesAndRedactsTokenizedPaths() throws Exception {
        var recorder = mock(HttpAuditRecorder.class);
        var interceptor = new BusinessRequestAuditInterceptor(recorder);
        var staticRequest = new MockHttpServletRequest("GET", "/css/common.css");
        interceptor.preHandle(staticRequest, new MockHttpServletResponse(), new Object());
        interceptor.afterCompletion(staticRequest, new MockHttpServletResponse(), new Object(), null);
        verifyNoInteractions(recorder);

        var tokenRequest = new MockHttpServletRequest("GET", "/api/auth/reset-password/SECRET");
        var response = new MockHttpServletResponse();
        interceptor.preHandle(tokenRequest, response, new Object());
        interceptor.afterCompletion(tokenRequest, response, new Object(), null);
        verify(recorder).record(eq("GET"), eq("/[SENSITIVE_PATH_REDACTED]"), anyInt(),
                anyString(), anyString(), nullable(String.class), nullable(String.class), anyLong());
    }
}
