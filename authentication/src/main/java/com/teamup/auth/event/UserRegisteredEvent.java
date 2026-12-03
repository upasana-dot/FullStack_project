package com.teamup.auth.event;

/**
 * Domain event published when a new user account is registered, allowing profile creation in backend.
 */
public record UserRegisteredEvent(
    Long userId,
    String email,
    String fullName,
    String primaryRole
) {
}

