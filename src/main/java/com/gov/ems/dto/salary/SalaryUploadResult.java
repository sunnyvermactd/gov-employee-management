package com.gov.ems.dto.salary;

import lombok.*;
import java.util.ArrayList;
import java.util.List;

@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class SalaryUploadResult {
    private int inserted;
    private int updated;
    private int skipped;
    @Builder.Default private List<String> errors = new ArrayList<>();
}
