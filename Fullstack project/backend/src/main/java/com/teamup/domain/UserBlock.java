package com.teamup.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(
    name = "user_blocks",
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_user_block_pair", columnNames = {"blocker_id", "blocked_id"})
    }
)
public class UserBlock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "blocker_id", nullable = false)
    private Long blockerId;

    @Column(name = "blocked_id", nullable = false)
    private Long blockedId;

    @Column(length = 255)
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    protected UserBlock() {
    }

    public UserBlock(Long blockerId, Long blockedId, String reason) {
        if (blockerId.equals(blockedId)) {
            throw new IllegalArgumentException("Cannot block yourself");
        }
        this.blockerId = blockerId;
        this.blockedId = blockedId;
        this.reason = reason;
        this.createdAt = OffsetDateTime.now();
    }

    public Long getId() { return id; }
    public Long getBlockerId() { return blockerId; }
    public Long getBlockedId() { return blockedId; }
    public String getReason() { return reason; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}

