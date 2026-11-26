package com.gov.ems.dto.admin;

import com.gov.ems.dto.employee.EmployeeProfileResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DashboardStatsDto {
    private long totalEmployees;
    private long activeEmployees;
    private long pendingProfiles;
    private long completedProfiles;
    private String officeType;
    private String officeName;
    private List<EmployeeProfileResponse> recentEmployees;
    private long retiringWithin30Days;
    private long retiringWithin6Months;
    private long retiringWithin12Months;
    private long serviceBookComplete;
    private long serviceBookPending;
}
