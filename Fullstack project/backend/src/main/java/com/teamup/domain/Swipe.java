package com.teamup.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(
    name = "swipes",
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_swipe_event_swiper_target", columnNames = {"event_id", "swiper_id", "target_id"})
    }
)
public class Swipe {

    public enum Direction {
        LIKE,
        PASS
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(name = "swiper_id", nullable = false)
    private Long swiperId;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Direction direction;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    protected Swipe() {
    }

    public Swipe(Long eventId, Long swiperId, Long targetId, Direction direction) {
        if (swiperId.equals(targetId)) {
            throw new IllegalArgumentException("Cannot swipe on yourself");
        }
        this.eventId = eventId;
        this.swiperId = swiperId;
        this.targetId = targetId;
        this.direction = direction;
        this.createdAt = OffsetDateTime.now();
    }

    public Long getId() { return id; }
    public Long getEventId() { return eventId; }
    public Long getSwiperId() { return swiperId; }
    public Long getTargetId() { return targetId; }
    public Direction getDirection() { return direction; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}

