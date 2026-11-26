package com.gov.ems.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDate;

/** Child name and date of birth are stored together in the existing family tables. */
@Embeddable
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployeeFamilyChild {
    @Column(name = "child_name", length = 100)
    private String name;

    @Column(name = "child_dob")
    private LocalDate dateOfBirth;
}
