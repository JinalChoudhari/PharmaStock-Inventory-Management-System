package com.pharmastock.controller;

import com.pharmastock.security.AppUserDetails;
import com.pharmastock.security.CurrentUser;
import com.pharmastock.service.DashboardService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DashboardController {
    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    /** Each role gets its own dashboard template and data set. */
    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        AppUserDetails me = CurrentUser.details();
        boolean staff = !me.isManagerOrAdmin();
        model.addAttribute("d", dashboardService.build(staff, me.getId()));
        if (me.isAdmin()) return "dashboard/admin";
        if (me.isManagerOrAdmin()) return "dashboard/manager";
        return "dashboard/staff";
    }
}
