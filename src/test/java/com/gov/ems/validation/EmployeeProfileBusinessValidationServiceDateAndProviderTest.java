package com.gov.ems.validation;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import com.gov.ems.dto.employee.EmployeeQualificationRequest;
import com.gov.ems.dto.employee.EmployeeTrainingRequest;
import com.gov.ems.exception.BusinessValidationException;
import static org.junit.jupiter.api.Assertions.*;

class EmployeeProfileBusinessValidationServiceDateAndProviderTest {
    private final EmployeeProfileBusinessValidationService validator =
        new EmployeeProfileBusinessValidationService(null, null);
    private static final LocalDate DOB = LocalDate.of(1990, 1, 1);

    @Test void qualificationStartDateMustBeAfterBirth() {
        for (LocalDate invalid : new LocalDate[]{DOB.minusDays(1), DOB}) {
            EmployeeQualificationRequest req = new EmployeeQualificationRequest();
            req.setQualificationName("Bachelor of Arts");
            req.setStartDate(invalid);
            assertThrows(BusinessValidationException.class,
                () -> validator.validateQualification(req, null, null, DOB));
        }
        EmployeeQualificationRequest valid = new EmployeeQualificationRequest();
        valid.setQualificationName("Bachelor of Arts");
        valid.setStartDate(DOB.plusDays(1));
        assertDoesNotThrow(() -> validator.validateQualification(valid, null, null, DOB));
    }

    @Test void trainingFromDateMustBeAfterBirthAndWithinDateRange() {
        for (LocalDate invalid : new LocalDate[]{DOB.minusDays(1), DOB}) {
            EmployeeTrainingRequest req = new EmployeeTrainingRequest();
            req.setTrainingName("Java Training");
            req.setFromDate(invalid);
            assertThrows(BusinessValidationException.class,
                () -> validator.validateTraining(req, null, null, DOB));
        }
        EmployeeTrainingRequest valid = new EmployeeTrainingRequest();
        valid.setTrainingName("Java Training");
        valid.setFromDate(DOB.plusDays(1));
        valid.setToDate(DOB.plusDays(3));
        valid.setTrainingInstitute("A".repeat(100));
        assertDoesNotThrow(() -> validator.validateTraining(valid, null, null, DOB));
        valid.setToDate(DOB);
        assertThrows(BusinessValidationException.class,
            () -> validator.validateTraining(valid, null, null, DOB));
    }

    @Test void instituteAllowsHundredCharactersButNotHundredOne() {
        EmployeeTrainingRequest req = new EmployeeTrainingRequest();
        req.setTrainingName("Institute Training");
        req.setTrainingInstitute("A".repeat(100));
        assertDoesNotThrow(() -> validator.validateTraining(req, null, null, DOB));
        req.setTrainingInstitute("A".repeat(101));
        assertThrows(BusinessValidationException.class,
            () -> validator.validateTraining(req, null, null, DOB));
    }

    @Test void postingAndServiceHistoryLocationAreOptional() {
        com.gov.ems.dto.employee.EmployeeServiceHistoryRequest request =
            new com.gov.ems.dto.employee.EmployeeServiceHistoryRequest();
        request.setDesignationId(1L);
        request.setOfficeId(2L);
        request.setOfficeTypeCode("UNIT");
        request.setFromDate(LocalDate.of(2020, 1, 1));
        assertDoesNotThrow(() -> validator.validateCurrentPosting(request, null, null));
        assertDoesNotThrow(() -> validator.validateServiceHistory(request, null, null));
    }
}
