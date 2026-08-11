package com.gov.ems.dto.auth;

import com.gov.ems.common.enums.ApprovalStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SignupResponse {
    private Long id;
    private String fullName;
    private String email;
    private ApprovalStatus status;
    private String message;
}
