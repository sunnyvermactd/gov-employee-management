package com.gov.ems.validation;

import java.time.LocalDate;

public interface DateRangeRecord {
    Long getId();
    LocalDate getStartDate();
    LocalDate getEndDate();
}
