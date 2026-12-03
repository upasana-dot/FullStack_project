package com.teamup.domain;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "messages")
public class Message {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "match_id", nullable = false)
    private Long matchId;

    @Column(name = "sender_id", nullable = false)
    private Long senderId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "sent_at", nullable = false, updatable = false)
    private OffsetDateTime sentAt = OffsetDateTime.now();

    protected Message() {
    }

    public Message(Long matchId, Long senderId, String content) {
        this.matchId = matchId;
        this.senderId = senderId;
        this.content = content;
        this.sentAt = OffsetDateTime.now();
    }

    public Long getId() { return id; }
    public Long getMatchId() { return matchId; }
    public Long getSenderId() { return senderId; }
    public String getContent() { return content; }
    public OffsetDateTime getSentAt() { return sentAt; }
}

