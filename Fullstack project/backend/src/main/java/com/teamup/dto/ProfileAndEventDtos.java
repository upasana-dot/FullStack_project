package com.teamup.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public final class ProfileAndEventDtos {

    private ProfileAndEventDtos() {
    }

    public record ProfileDto(
        Long userId,
        String email,
        String role,
        String fullName,
        String headline,
        String bio,
        String primaryRole,
        Integer availabilityHours,
        String timezone,
        String experienceLevel,
        String preferredMode,
        String githubUrl,
        String portfolioUrl,
        Set<String> skills
    ) {}

    public record UpdateProfileRequest(
        @NotBlank @Size(min = 2, max = 120) String fullName,
        @Size(max = 180) String headline,
        @Size(max = 2000) String bio,
        @NotBlank @Size(max = 64) String primaryRole,
        @NotNull @Min(1) @Max(24) Integer availabilityHours,
        @NotBlank @Size(max = 64) String timezone,
        @NotBlank String experienceLevel,
        @NotBlank String preferredMode,
        @Size(max = 255) String githubUrl,
        @Size(max = 255) String portfolioUrl,
        Set<String> skills
    ) {}

    public record EventDto(
        Long id,
        String title,
        String description,
        String theme,
        String location,
        LocalDate startDate,
        LocalDate endDate,
        Integer maxTeamSize,
        boolean active,
        long participantCount,
        boolean joined
    ) {}

    public record CreateEventRequest(
        @NotBlank @Size(max = 160) String title,
        @NotBlank @Size(max = 3000) String description,
        @NotBlank @Size(max = 120) String theme,
        @NotBlank @Size(max = 120) String location,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @NotNull @Min(2) @Max(10) Integer maxTeamSize
    ) {}

    public record CandidateExplanationBreakdown(
        List<String> complementarySkills,
        List<String> sharedSkills,
        String roleSynergy,
        String availabilityOverlap,
        String modeCompatibility
    ) {}

    public record CandidateDto(
        Long userId,
        String fullName,
        String headline,
        String bio,
        String primaryRole,
        Integer availabilityHours,
        String timezone,
        String experienceLevel,
        String preferredMode,
        String githubUrl,
        String portfolioUrl,
        Set<String> skills,
        int matchScore,
        String explanation,
        CandidateExplanationBreakdown breakdown,
        boolean likedYouAlready,
        String currentTeamName
    ) {}
}

