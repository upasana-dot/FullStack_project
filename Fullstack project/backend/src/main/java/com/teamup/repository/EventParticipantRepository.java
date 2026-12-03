package com.teamup.repository;

import com.teamup.domain.EventParticipant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventParticipantRepository extends JpaRepository<EventParticipant, EventParticipant.EventParticipantId> {
    boolean existsByIdEventIdAndIdUserId(Long eventId, Long userId);
    List<EventParticipant> findByIdEventId(Long eventId);
    long countByIdEventId(Long eventId);
}

