package com.rescatto.impact;

import com.rescatto.common.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/businesses/me/dashboard")
@PreAuthorize("hasRole('BUSINESS')")
@RequiredArgsConstructor
public class BusinessDashboardController {

    private final BusinessDashboardService dashboardService;

    /** {@code days}: ventana en días hasta hoy (1 a 90). Por defecto 30. */
    @GetMapping
    public BusinessDashboardResponse dashboard(@AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(defaultValue = "30") int days) {
        return dashboardService.dashboard(actor.id(), days);
    }
}
