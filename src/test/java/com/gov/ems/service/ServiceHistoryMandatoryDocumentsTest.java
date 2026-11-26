package com.gov.ems.service;

import com.gov.ems.dto.employee.EmployeeServiceHistoryRequest;
import com.gov.ems.exception.BusinessValidationException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;

class ServiceHistoryMandatoryDocumentsTest {
    private final EmployeeProfileService service = org.mockito.Mockito.mock(EmployeeProfileService.class,
            org.mockito.Mockito.CALLS_REAL_METHODS);

    @Test
    void aNewRecordRequiresAllThreeOrders() {
        EmployeeServiceHistoryRequest req = new EmployeeServiceHistoryRequest();
        req.setTransferOrder(file("transferOrder"));
        req.setMovementOrder(file("movementOrder"));
        var ex = assertThrows(BusinessValidationException.class,
                () -> ReflectionTestUtils.invokeMethod(service, "validateRequiredServiceDocuments", req));
        assertTrue(ex.getMessage().contains("Release Order"));
        req.setReleaseOrder(file("releaseOrder"));
        assertDoesNotThrow(() -> ReflectionTestUtils.invokeMethod(service, "validateRequiredServiceDocuments", req));
    }

    private MockMultipartFile file(String name) {
        return new MockMultipartFile(name, name + ".pdf", "application/pdf", "%PDF-1.7".getBytes());
    }
}
