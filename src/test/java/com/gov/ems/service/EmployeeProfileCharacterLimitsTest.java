package com.gov.ems.service;

import com.gov.ems.dto.employee.EmployeeQualificationRequest;
import com.gov.ems.dto.employee.EmployeeTrainingRequest;
import com.gov.ems.exception.BusinessValidationException;
import com.gov.ems.validation.EmployeeProfileBusinessValidationService;
import org.junit.jupiter.api.Test;

import java.util.function.BiConsumer;
import static org.junit.jupiter.api.Assertions.*;

class EmployeeProfileCharacterLimitsTest {
    private final EmployeeProfileBusinessValidationService validation =
            new EmployeeProfileBusinessValidationService(null, null);

    private record QualificationField(String label, int max, BiConsumer<EmployeeQualificationRequest, String> setter) {}
    private record TrainingField(String label, int max, BiConsumer<EmployeeTrainingRequest, String> setter) {}

    private static final QualificationField[] QUALIFICATION_FIELDS = {
            new QualificationField("Qualification Name", 30, EmployeeQualificationRequest::setQualificationName),
            new QualificationField("Qualification Type", 25, EmployeeQualificationRequest::setQualificationType),
            new QualificationField("Specialization", 25, EmployeeQualificationRequest::setSpecialization),
            new QualificationField("Board / University", 50, EmployeeQualificationRequest::setBoardUniversity),
            new QualificationField("Grade", 5, EmployeeQualificationRequest::setGrade),
            new QualificationField("Roll Number", 15, EmployeeQualificationRequest::setRollNumber)
    };
    private static final TrainingField[] TRAINING_FIELDS = {
            new TrainingField("Training Name", 30, EmployeeTrainingRequest::setTrainingName),
            new TrainingField("Training Type", 25, EmployeeTrainingRequest::setTrainingType),
            new TrainingField("Training Institute / Provider", 100, EmployeeTrainingRequest::setTrainingInstitute),
            new TrainingField("Certificate Number", 20, EmployeeTrainingRequest::setCertificateNumber)
    };

    @Test
    void qualificationsAcceptExactlyMaximumTotalCharactersAndRejectOneExtra() {
        for (QualificationField field : QUALIFICATION_FIELDS) {
            EmployeeQualificationRequest request = new EmployeeQualificationRequest();
            request.setQualificationName("Degree");
            field.setter.accept(request, "a".repeat(field.max));
            assertDoesNotThrow(() -> validation.validateQualification(request), field.label);

            field.setter.accept(request, "a".repeat(field.max + 1));
            BusinessValidationException ex = assertThrows(BusinessValidationException.class,
                    () -> validation.validateQualification(request), field.label);
            assertTrue(ex.getMessage().contains(field.max + " characters"), field.label + ": " + ex.getMessage());
        }
    }

    @Test
    void trainingAcceptExactlyMaximumTotalCharactersAndRejectOneExtra() {
        for (TrainingField field : TRAINING_FIELDS) {
            EmployeeTrainingRequest request = new EmployeeTrainingRequest();
            request.setTrainingName("Training");
            field.setter.accept(request, "a".repeat(field.max));
            assertDoesNotThrow(() -> validation.validateTraining(request), field.label);

            field.setter.accept(request, "a".repeat(field.max + 1));
            BusinessValidationException ex = assertThrows(BusinessValidationException.class,
                    () -> validation.validateTraining(request), field.label);
            assertTrue(ex.getMessage().contains(field.max + " characters"), field.label + ": " + ex.getMessage());
        }
    }

    @Test
    void spacesAndMultipleWordsCountTowardTheWholeField() {
        EmployeeQualificationRequest q = new EmployeeQualificationRequest();
        q.setQualificationName("Bachelor of Technology"); // 22 chars
        q.setGrade("A + B"); // 5 chars
        q.setRollNumber("123 456 789");
        assertDoesNotThrow(() -> validation.validateQualification(q));
        q.setGrade("A + B "); // 6 incl trailing space
        assertThrows(BusinessValidationException.class, () -> validation.validateQualification(q));
        q.setGrade("A");
        q.setQualificationName("word ".repeat(6) + "x"); // 31 chars but only 7 words
        assertThrows(BusinessValidationException.class, () -> validation.validateQualification(q));
    }

    @Test
    void noWordCountRuleRemains() {
        EmployeeQualificationRequest q = new EmployeeQualificationRequest();
        q.setQualificationName("a b c d e f g h i j k l m n o"); // 29 chars, 15 words
        assertDoesNotThrow(() -> validation.validateQualification(q));
    }
}
