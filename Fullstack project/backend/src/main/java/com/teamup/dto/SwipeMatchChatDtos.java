package com.teamup.dto;

import com.teamup.domain.Swipe;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.Set;

public final class SwipeMatchChatDtos {

    private SwipeMatchChatDtos() {
    }

    public record SwipeRequest(
        @NotNull Long eventId,
        @NotNull Long targetUserId,
        @NotNull Swipe.Direction direction
    ) {}

    public record SwipeResponse(
        Long swipeId,
        Long eventId,
        Long targetUserId,
        Swipe.Direction direction,
        boolean mutualMatch,
        Long matchId
    ) {}

    public record MatchDto(
        Long matchId,
        Long eventId,
        String eventTitle,
        Long partnerUserId,
        String partnerName,
        String partnerPrimaryRole,
        Set<String> partnerSkills,
        String partnerTimezone,
        Integer partnerAvailabilityHours,
        OffsetDateTime matchedAt,
        String lastMessagePreview,
        OffsetDateTime lastMessageAt
    ) {}

    public record ChatMessageRequest(
        @NotBlank @Size(max = 2000) String content
    ) {}

    public record ChatMessageDto(
        Long id,
        Long matchId,
        Long senderId,
        String senderName,
        String content,
        OffsetDateTime sentAt
    ) {}
}

