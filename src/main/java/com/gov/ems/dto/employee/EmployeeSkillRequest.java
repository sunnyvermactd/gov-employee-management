package com.gov.ems.dto.employee;
import jakarta.validation.constraints.*; import lombok.*; import java.math.BigDecimal;
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class EmployeeSkillRequest { public Long recordId; public Long skillId; public String skillLevel; public String otherSkill; @DecimalMin("0.0") public BigDecimal yearsOfExperience; }
