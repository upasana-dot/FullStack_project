package com.teamup.controller;

import com.teamup.auth.model.Role;
import com.teamup.auth.security.AuthPrincipal;
import com.teamup.dto.TeamAndSafetyDtos.*;
import com.teamup.service.TeamService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class TeamController {

    private final TeamService teamService;

    public TeamController(TeamService teamService) {
        this.teamService = teamService;
    }

    @PostMapping("/teams")
    @ResponseStatus(HttpStatus.CREATED)
    public TeamDto createTeam(
        @AuthenticationPrincipal AuthPrincipal principal,
        @Valid @RequestBody CreateTeamRequest request
    ) {
        return teamService.createTeam(principal.getUserId(), request);
    }

    @GetMapping("/teams")
    public List<TeamDto> listTeams(
        @RequestParam(required = false) Long eventId,
        @AuthenticationPrincipal AuthPrincipal principal
    ) {
        return teamService.listTeams(eventId, principal.getUserId());
    }

    @GetMapping("/teams/{id}")
    public TeamDto getTeam(@PathVariable Long id) {
        return teamService.getTeam(id);
    }

    @PostMapping("/teams/{id}/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    public InvitationDto sendInvitation(
        @PathVariable Long id,
        @AuthenticationPrincipal AuthPrincipal principal,
        @Valid @RequestBody CreateInvitationRequest request
    ) {
        return teamService.sendInvitation(id, principal.getUserId(), request);
    }

    @GetMapping("/teams/{id}/invitations")
    public List<InvitationDto> getTeamInvitations(
        @PathVariable Long id,
        @AuthenticationPrincipal AuthPrincipal principal
    ) {
        return teamService.getTeamInvitations(id, principal.getUserId());
    }

    @GetMapping("/invitations/me")
    public List<InvitationDto> getMyInvitations(@AuthenticationPrincipal AuthPrincipal principal) {
        return teamService.getMyInvitations(principal.getUserId());
    }

    @PostMapping("/invitations/{id}/accept")
    public TeamDto acceptInvitation(
        @PathVariable Long id,
        @AuthenticationPrincipal AuthPrincipal principal
    ) {
        return teamService.acceptInvitation(id, principal.getUserId());
    }

    @PostMapping("/invitations/{id}/decline")
    public InvitationDto declineInvitation(
        @PathVariable Long id,
        @AuthenticationPrincipal AuthPrincipal principal
    ) {
        return teamService.declineInvitation(id, principal.getUserId());
    }

    @PostMapping("/teams/{id}/transfer-captain")
    public TeamDto transferCaptain(
        @PathVariable Long id,
        @AuthenticationPrincipal AuthPrincipal principal,
        @Valid @RequestBody TransferCaptainRequest request
    ) {
        boolean isAdmin = principal.getRole() == Role.ADMIN;
        return teamService.transferCaptaincy(id, principal.getUserId(), isAdmin, request.newCaptainId());
    }

    @DeleteMapping("/teams/{id}/leave")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leaveTeam(@PathVariable Long id, @AuthenticationPrincipal AuthPrincipal principal) {
        teamService.leaveTeam(id, principal.getUserId());
    }
}

