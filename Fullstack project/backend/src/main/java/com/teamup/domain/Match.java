package com.teamup.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

/**
 * Represents a mutual LIKE match inside a hackathon event.
 * Enforces canonical ordering (userLowId < userHighId) so at most one Match row exists per pair per event.
 */
@Entity
@Table(
    name = "matches",
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_match_event_pair", columnNames = {"event_id", "user_low_id", "user_high_id"})
    }
)
public class Match {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(name = "user_low_id", nullable = false)
    private Long userLowId;

    @Column(name = "user_high_id", nullable = false)
    private Long userHighId;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    protected Match() {
    }

    public Match(Long eventId, Long userA, Long userB) {
        if (userA.equals(userB)) {
            throw new IllegalArgumentException("Cannot create match with same user");
        }
        this.eventId = eventId;
        this.userLowId = Math.min(userA, userB);
        this.userHighId = Math.max(userA, userB);
        this.active = true;
        this.createdAt = OffsetDateTime.now();
    }

    public boolean involves(Long userId) {
        return userLowId.equals(userId) || userHighId.equals(userId);
    }

    public Long getOtherUserId(Long userId) {
        if (userLowId.equals(userId)) {
            return userHighId;
        }
        if (userHighId.equals(userId)) {
            return userLowId;
        }
        throw new IllegalArgumentException("User " + userId + " is not part of match " + id);
    }

    public Long getId() { return id; }
    public Long getEventId() { return eventId; }
    public Long getUserLowId() { return userLowId; }
    public Long getUserHighId() { return userHighId; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}

