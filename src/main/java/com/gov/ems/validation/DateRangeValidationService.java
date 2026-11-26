package com.gov.ems.validation;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;

import com.gov.ems.exception.BusinessValidationException;

@Service
public class DateRangeValidationService {
    public void validateNoOverlap(String sectionName, LocalDate start, LocalDate end, Long ignoreId,
            List<? extends DateRangeRecord> existingRecords) {
        if (start == null) {
            throw new BusinessValidationException(sectionName + " start date is required.");
        }
        if (end != null && start.isAfter(end)) {
            throw new BusinessValidationException(sectionName + " start date cannot be after end date.");
        }
        LocalDate requestedEnd = end == null ? LocalDate.MAX : end;
        for (DateRangeRecord existing : existingRecords) {
            if (ignoreId != null && ignoreId.equals(existing.getId())) continue;
            LocalDate existingStart = existing.getStartDate();
            if (existingStart == null) continue;
            LocalDate existingEnd = existing.getEndDate() == null ? LocalDate.MAX : existing.getEndDate();
            // Inclusive date ranges: touching on the same date is an overlap.
            if (!start.isAfter(existingEnd) && !requestedEnd.isBefore(existingStart)) {
                throw new BusinessValidationException(sectionName + " dates overlap with an existing "
                        + sectionName.toLowerCase() + " record. Please select a non-overlapping date range.");
            }
        }
    }
}
