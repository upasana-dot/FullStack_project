package com.teamup.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "invitations")
public class Invitation {

    public enum Status {
        PENDING,
        ACCEPTED,
        DECLINED,
        CANCELLED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "team_id", nullable = false)
    private Long teamId;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(name = "inviter_id", nullable = false)
    private Long inviterId;

    @Column(name = "invitee_id", nullable = false)
    private Long inviteeId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private Status status = Status.PENDING;

    @Column(length = 500)
    private String message;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    @Column(name = "responded_at")
    private OffsetDateTime respondedAt;

    protected Invitation() {
    }

    public Invitation(Long teamId, Long eventId, Long inviterId, Long inviteeId, String message) {
        if (inviterId.equals(inviteeId)) {
            throw new IllegalArgumentException("Cannot invite yourself");
        }
        this.teamId = teamId;
        this.eventId = eventId;
        this.inviterId = inviterId;
        this.inviteeId = inviteeId;
        this.message = message;
        this.status = Status.PENDING;
        this.createdAt = OffsetDateTime.now();
    }

    public void markResponded(Status newStatus) {
        this.status = newStatus;
        this.respondedAt = OffsetDateTime.now();
    }

    public Long getId() { return id; }
    public Long getTeamId() { return teamId; }
    public Long getEventId() { return eventId; }
    public Long getInviterId() { return inviterId; }
    public Long getInviteeId() { return inviteeId; }
    public Status getStatus() { return status; }
    public String getMessage() { return message; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getRespondedAt() { return respondedAt; }
}

