package com.teamup.domain;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.Objects;

@Entity
@Table(name = "event_participants")
public class EventParticipant {

    @EmbeddedId
    private EventParticipantId id;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private OffsetDateTime joinedAt = OffsetDateTime.now();

    protected EventParticipant() {
    }

    public EventParticipant(Long eventId, Long userId) {
        this.id = new EventParticipantId(eventId, userId);
        this.joinedAt = OffsetDateTime.now();
    }

    public EventParticipantId getId() { return id; }
    public Long getEventId() { return id.getEventId(); }
    public Long getUserId() { return id.getUserId(); }
    public OffsetDateTime getJoinedAt() { return joinedAt; }

    @Embeddable
    public static class EventParticipantId implements Serializable {
        @Column(name = "event_id", nullable = false)
        private Long eventId;

        @Column(name = "user_id", nullable = false)
        private Long userId;

        protected EventParticipantId() {
        }

        public EventParticipantId(Long eventId, Long userId) {
            this.eventId = eventId;
            this.userId = userId;
        }

        public Long getEventId() { return eventId; }
        public Long getUserId() { return userId; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof EventParticipantId that)) return false;
            return Objects.equals(eventId, that.eventId) && Objects.equals(userId, that.userId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(eventId, userId);
        }
    }
}

