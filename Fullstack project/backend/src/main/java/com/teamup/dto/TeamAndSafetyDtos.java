package com.teamup.dto;

import com.teamup.domain.Invitation;
import com.teamup.domain.TeamMember;
import com.teamup.domain.UserReport;
import jakarta.validation.constraints.*;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;

public final class TeamAndSafetyDtos {

    private TeamAndSafetyDtos() {
    }

    public record CreateTeamRequest(
        @NotNull Long eventId,
        @NotBlank @Size(min = 2, max = 100) String name,
        @Size(max = 1000) String description,
        @Min(2) @Max(10) Integer maxSize
    ) {}

    public record TeamMemberDto(
        Long userId,
        String fullName,
        String primaryRole,
        Set<String> skills,
        TeamMember.TeamRole roleInTeam,
        OffsetDateTime joinedAt
    ) {}

    public record TeamDto(
        Long id,
        Long eventId,
        String eventTitle,
        String name,
        String description,
        Long captainId,
        String captainName,
        Integer maxSize,
        Integer currentSize,
        List<TeamMemberDto> members,
        OffsetDateTime createdAt
    ) {}

    public record CreateInvitationRequest(
        @NotNull Long inviteeId,
        @Size(max = 500) String message
    ) {}

    public record InvitationDto(
        Long id,
        Long teamId,
        String teamName,
        Long eventId,
        String eventTitle,
        Long inviterId,
        String inviterName,
        Long inviteeId,
        String inviteeName,
        Invitation.Status status,
        String message,
        Integer teamCurrentSize,
        Integer teamMaxSize,
        OffsetDateTime createdAt,
        OffsetDateTime respondedAt
    ) {}

    public record TransferCaptainRequest(
        @NotNull Long newCaptainId
    ) {}

    public record BlockUserRequest(
        @NotNull Long blockedUserId,
        @Size(max = 255) String reason
    ) {}

    public record BlockDto(
        Long id,
        Long blockedUserId,
        String blockedUserName,
        String reason,
        OffsetDateTime createdAt
    ) {}

    public record ReportUserRequest(
        @NotNull Long reportedUserId,
        Long matchId,
        @NotBlank @Size(max = 64) String category,
        @NotBlank @Size(max = 2000) String description
    ) {}

    public record ReportDto(
        Long id,
        Long reporterId,
        String reporterName,
        Long reportedId,
        String reportedName,
        Long matchId,
        String category,
        String description,
        UserReport.Status status,
        String adminNotes,
        OffsetDateTime createdAt,
        OffsetDateTime resolvedAt
    ) {}

    public record ResolveReportRequest(
        @NotNull UserReport.Status status,
        @Size(max = 2000) String adminNotes,
        Boolean suspendReportedUser
    ) {}

    public record AdminStatsDto(
        long totalUsers,
        long totalEvents,
        long totalMatches,
        long totalTeams,
        long openReports
    ) {}
}

