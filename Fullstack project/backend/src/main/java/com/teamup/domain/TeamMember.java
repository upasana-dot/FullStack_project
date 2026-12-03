package com.teamup.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(
    name = "team_members",
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_team_member_event_user", columnNames = {"event_id", "user_id"}),
        @UniqueConstraint(name = "uq_team_member_team_user", columnNames = {"team_id", "user_id"})
    }
)
public class TeamMember {

    public enum TeamRole {
        CAPTAIN,
        MEMBER
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "team_id", nullable = false)
    private Long teamId;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role_in_team", nullable = false, length = 24)
    private TeamRole roleInTeam = TeamRole.MEMBER;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private OffsetDateTime joinedAt = OffsetDateTime.now();

    protected TeamMember() {
    }

    public TeamMember(Long teamId, Long eventId, Long userId, TeamRole roleInTeam) {
        this.teamId = teamId;
        this.eventId = eventId;
        this.userId = userId;
        this.roleInTeam = roleInTeam == null ? TeamRole.MEMBER : roleInTeam;
        this.joinedAt = OffsetDateTime.now();
    }

    public Long getId() { return id; }
    public Long getTeamId() { return teamId; }
    public Long getEventId() { return eventId; }
    public Long getUserId() { return userId; }
    public TeamRole getRoleInTeam() { return roleInTeam; }
    public void setRoleInTeam(TeamRole roleInTeam) { this.roleInTeam = roleInTeam; }
    public OffsetDateTime getJoinedAt() { return joinedAt; }
}

