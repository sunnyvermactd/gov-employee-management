package com.gov.ems.controller.web;

import com.gov.ems.dto.admin.DashboardStatsDto;
import com.gov.ems.security.UserPrincipal;
import com.gov.ems.service.EmployeeProfileService;
import com.gov.ems.common.enums.RoleCode;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiredArgsConstructor
public class DashboardWebController {

    private final EmployeeProfileService profileService;

    @GetMapping("/dashboard")
    public String showDashboard(@AuthenticationPrincipal UserPrincipal userPrincipal, Model model) {
        if (userPrincipal == null) {
            return "redirect:/signin";
        }
        if ("EMPLOYEE".equals(userPrincipal.getRoleCode()) && userPrincipal.getEmployeeCode() != null) {
            return profileService.findProfileIdByEmployeeCode(userPrincipal.getEmployeeCode())
                    .map(id -> "redirect:/employees/" + id)
                    .orElse("redirect:/signin?error=Employee+profile+not+linked");
        }
        DashboardStatsDto stats = profileService.getDashboardStats(userPrincipal);
        model.addAttribute("user", userPrincipal);
        String dashboardTitle;
        if (RoleCode.SUPER_ADMIN.name().equals(userPrincipal.getRoleCode())
                || RoleCode.DEPARTMENT_ADMIN.name().equals(userPrincipal.getRoleCode())) {
            dashboardTitle = "All Offices Dashboard";
        } else {
            dashboardTitle = (stats.getOfficeName() == null ? "Office" : stats.getOfficeName()) + " Dashboard";
        }
        model.addAttribute("dashboardTitle", dashboardTitle);
        model.addAttribute("stats", stats);
        return "dashboard/dashboard";
    }
}
