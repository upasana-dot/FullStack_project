package com.teamup.controller;

import com.teamup.auth.security.AuthPrincipal;
import com.teamup.dto.TeamAndSafetyDtos.*;
import com.teamup.service.SafetyService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/safety")
public class SafetyController {

    private final SafetyService safetyService;

    public SafetyController(SafetyService safetyService) {
        this.safetyService = safetyService;
    }

    @PostMapping("/blocks")
    @ResponseStatus(HttpStatus.CREATED)
    public BlockDto blockUser(
        @AuthenticationPrincipal AuthPrincipal principal,
        @Valid @RequestBody BlockUserRequest request
    ) {
        return safetyService.blockUser(principal.getUserId(), request);
    }

    @DeleteMapping("/blocks/{blockedUserId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unblockUser(
        @PathVariable Long blockedUserId,
        @AuthenticationPrincipal AuthPrincipal principal
    ) {
        safetyService.unblockUser(principal.getUserId(), blockedUserId);
    }

    @GetMapping("/blocks")
    public List<BlockDto> getMyBlocks(@AuthenticationPrincipal AuthPrincipal principal) {
        return safetyService.getMyBlocks(principal.getUserId());
    }

    @PostMapping("/reports")
    @ResponseStatus(HttpStatus.CREATED)
    public ReportDto submitReport(
        @AuthenticationPrincipal AuthPrincipal principal,
        @Valid @RequestBody ReportUserRequest request
    ) {
        return safetyService.submitReport(principal.getUserId(), request);
    }
}

