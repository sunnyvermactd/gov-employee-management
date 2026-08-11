package com.gov.ems.dto.admin;

import com.gov.ems.common.enums.ApprovalStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApprovalDecisionRequest {

    @NotNull(message = "Approval status is required")
    private ApprovalStatus status;

    private String remarks;
}
