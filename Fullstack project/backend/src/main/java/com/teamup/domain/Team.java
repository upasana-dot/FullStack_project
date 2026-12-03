package com.teamup.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(
    name = "teams",
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_team_event_name", columnNames = {"event_id", "name"})
    }
)
public class Team {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description = "";

    @Column(name = "captain_id", nullable = false)
    private Long captainId;

    @Column(name = "max_size", nullable = false)
    private Integer maxSize = 4;

    @Column(name = "current_size", nullable = false)
    private Integer currentSize = 1;

    @Version
    @Column(nullable = false)
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    protected Team() {
    }

    public Team(Long eventId, String name, String description, Long captainId, Integer maxSize) {
        this.eventId = eventId;
        this.name = name;
        this.description = description == null ? "" : description;
        this.captainId = captainId;
        this.maxSize = maxSize == null ? 4 : maxSize;
        this.currentSize = 1;
        this.createdAt = OffsetDateTime.now();
    }

    public boolean hasOpenSlot() {
        return currentSize < maxSize;
    }

    public void incrementSize() {
        if (!hasOpenSlot()) {
            throw new IllegalStateException("Team has reached maximum size of " + maxSize);
        }
        this.currentSize = this.currentSize + 1;
    }

    public void decrementSize() {
        if (this.currentSize > 1) {
            this.currentSize = this.currentSize - 1;
        }
    }

    public Long getId() { return id; }
    public Long getEventId() { return eventId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Long getCaptainId() { return captainId; }
    public void setCaptainId(Long captainId) { this.captainId = captainId; }
    public Integer getMaxSize() { return maxSize; }
    public Integer getCurrentSize() { return currentSize; }
    public Long getVersion() { return version; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}

