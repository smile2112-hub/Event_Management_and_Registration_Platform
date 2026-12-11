package com.addon.eventplatform.event;

import com.addon.eventplatform.organization.OrganizationPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Returns the current organization's event and registration summary. */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {
    private final EventService service;

    public DashboardController(EventService service) {
        this.service = service;
    }

    /** Returns event and registration totals for the authenticated organization. */
    @GetMapping
    public ApiModels.DashboardView get(@AuthenticationPrincipal OrganizationPrincipal principal) {
        return service.dashboard(principal);
    }
}
