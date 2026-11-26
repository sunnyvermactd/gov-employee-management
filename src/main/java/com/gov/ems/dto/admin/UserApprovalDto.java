package com.gov.ems.dto.admin;

import com.gov.ems.common.enums.ApprovalStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserApprovalDto {
    private Long id;
    private Long userId;
    private String userFullName;
    private String userEmail;
    private String userMobileNo;
    private String officeType;
    private String officeName;
    private String roleCode;
    private String accountType;
    private ApprovalStatus status;
    private boolean otpBypassed;
    private String remarks;
    private String approvedByName;
    private LocalDateTime approvedAt;
    private LocalDateTime createdAt;
}
