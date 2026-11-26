package com.gov.ems.validation;

import com.gov.ems.exception.BusinessValidationException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EmployeeProfileBusinessValidationServicePranTest {
    private final EmployeeProfileBusinessValidationService validator =
            new EmployeeProfileBusinessValidationService(null, null);

    @Test
    void validTwelveDigitPranIsAccepted() {
        assertDoesNotThrow(() -> validator.validateIdentity("ABCDE1234F", null, "123456789012"));
    }

    @Test
    void blankPranIsOptional() {
        assertDoesNotThrow(() -> validator.validateIdentity("ABCDE1234F", null, ""));
        assertDoesNotThrow(() -> validator.validateIdentity("ABCDE1234F", null, null));
    }

    @Test
    void wrongLengthOrNonDigitPranIsRejected() {
        for (String pran : new String[] {"12345678901", "1234567890123", "A23456789012"}) {
            assertThrows(BusinessValidationException.class,
                    () -> validator.validateIdentity("ABCDE1234F", null, pran));
        }
    }

    @Test
    void gpfRemainsUnrestricted() {
        String arbitraryGpf = "GPF #A/2026 with spaces & symbols !@#$";
        assertDoesNotThrow(() -> validator.validateIdentity("ABCDE1234F", arbitraryGpf, "123456789012"));
    }
}
