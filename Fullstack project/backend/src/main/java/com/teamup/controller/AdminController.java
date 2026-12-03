package com.teamup.controller;

import com.teamup.auth.dto.UserSummaryDto;
import com.teamup.auth.security.AuthPrincipal;
import com.teamup.dto.ProfileAndEventDtos.CreateEventRequest;
import com.teamup.dto.ProfileAndEventDtos.EventDto;
import com.teamup.dto.TeamAndSafetyDtos.AdminStatsDto;
import com.teamup.dto.TeamAndSafetyDtos.ReportDto;
import com.teamup.dto.TeamAndSafetyDtos.ResolveReportRequest;
import com.teamup.service.AdminService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @PostMapping("/events")
    @ResponseStatus(HttpStatus.CREATED)
    public EventDto createEvent(
        @AuthenticationPrincipal AuthPrincipal principal,
        @Valid @RequestBody CreateEventRequest request
    ) {
        return adminService.createEvent(principal.getUserId(), request);
    }

    @GetMapping("/reports")
    public List<ReportDto> listReports() {
        return adminService.listReports();
    }

    @PatchMapping("/reports/{id}")
    public ReportDto resolveReport(
        @PathVariable Long id,
        @Valid @RequestBody ResolveReportRequest request
    ) {
        return adminService.resolveReport(id, request);
    }

    @PatchMapping("/users/{id}/suspend")
    public UserSummaryDto suspendUser(
        @PathVariable Long id,
        @RequestBody Map<String, Boolean> body
    ) {
        boolean suspended = Boolean.TRUE.equals(body.get("suspended"));
        return adminService.setSuspended(id, suspended);
    }

    @GetMapping("/stats")
    public AdminStatsDto getStats() {
        return adminService.getStats();
    }
}

