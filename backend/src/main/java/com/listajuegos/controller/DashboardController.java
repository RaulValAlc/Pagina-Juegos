package com.listajuegos.controller;

import com.listajuegos.dto.DashboardResponse;
import com.listajuegos.security.AuthenticatedUser;
import com.listajuegos.service.DashboardService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
@Tag(name = "Dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping
    public DashboardResponse get(@AuthenticationPrincipal AuthenticatedUser user) {
        return dashboardService.getDashboard(user.id());
    }
}
