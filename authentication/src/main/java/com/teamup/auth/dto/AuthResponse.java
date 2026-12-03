package com.teamup.auth.dto;

public record AuthResponse(
    String token,
    UserSummaryDto user
) {
}

