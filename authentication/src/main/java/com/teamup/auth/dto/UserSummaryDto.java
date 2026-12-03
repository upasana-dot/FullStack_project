package com.teamup.auth.dto;

import com.teamup.auth.model.Role;

public record UserSummaryDto(
    Long id,
    String email,
    Role role,
    boolean enabled,
    boolean suspended
) {
}

