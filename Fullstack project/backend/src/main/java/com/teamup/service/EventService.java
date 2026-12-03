package com.teamup.service;

import com.teamup.domain.Event;
import com.teamup.domain.EventParticipant;
import com.teamup.dto.ProfileAndEventDtos.EventDto;
import com.teamup.repository.EventParticipantRepository;
import com.teamup.repository.EventRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EventService {

    private final EventRepository eventRepository;
    private final EventParticipantRepository participantRepository;

    public EventService(EventRepository eventRepository, EventParticipantRepository participantRepository) {
        this.eventRepository = eventRepository;
        this.participantRepository = participantRepository;
    }

    @Transactional(readOnly = true)
    public List<EventDto> listEvents(Long currentUserId) {
        return eventRepository.findAllByOrderByStartDateAsc().stream()
            .map(e -> new EventDto(
                e.getId(),
                e.getTitle(),
                e.getDescription(),
                e.getTheme(),
                e.getLocation(),
                e.getStartDate(),
                e.getEndDate(),
                e.getMaxTeamSize(),
                e.isActive(),
                participantRepository.countByIdEventId(e.getId()),
                currentUserId != null && participantRepository.existsByIdEventIdAndIdUserId(e.getId(), currentUserId)
            ))
            .toList();
    }

    @Transactional
    public EventDto joinEvent(Long eventId, Long userId) {
        Event event = eventRepository.findById(eventId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        if (!event.isActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event is not active");
        }
        if (!participantRepository.existsByIdEventIdAndIdUserId(eventId, userId)) {
            participantRepository.save(new EventParticipant(eventId, userId));
        }
        return new EventDto(
            event.getId(),
            event.getTitle(),
            event.getDescription(),
            event.getTheme(),
            event.getLocation(),
            event.getStartDate(),
            event.getEndDate(),
            event.getMaxTeamSize(),
            event.isActive(),
            participantRepository.countByIdEventId(event.getId()),
            true
        );
    }
}

