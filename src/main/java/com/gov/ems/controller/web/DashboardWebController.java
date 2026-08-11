package com.gov.ems.controller.web;

import com.gov.ems.dto.admin.DashboardStatsDto;
import com.gov.ems.security.UserPrincipal;
import com.gov.ems.service.EmployeeProfileService;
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
        DashboardStatsDto stats = profileService.getDashboardStats(userPrincipal);
        model.addAttribute("user", userPrincipal);
        model.addAttribute("stats", stats);
        return "dashboard/dashboard";
    }
}
