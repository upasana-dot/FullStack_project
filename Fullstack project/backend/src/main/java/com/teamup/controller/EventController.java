package com.teamup.controller;

import com.teamup.auth.security.AuthPrincipal;
import com.teamup.dto.ProfileAndEventDtos.CandidateDto;
import com.teamup.dto.ProfileAndEventDtos.EventDto;
import com.teamup.service.CandidateRankingService;
import com.teamup.service.EventService;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/events")
public class EventController {

    private final EventService eventService;
    private final CandidateRankingService rankingService;

    public EventController(EventService eventService, CandidateRankingService rankingService) {
        this.eventService = eventService;
        this.rankingService = rankingService;
    }

    @GetMapping
    public List<EventDto> listEvents(@AuthenticationPrincipal AuthPrincipal principal) {
        Long userId = principal != null ? principal.getUserId() : null;
        return eventService.listEvents(userId);
    }

    @PostMapping("/{id}/join")
    public EventDto joinEvent(@PathVariable Long id, @AuthenticationPrincipal AuthPrincipal principal) {
        return eventService.joinEvent(id, principal.getUserId());
    }

    @GetMapping("/{id}/candidates")
    public List<CandidateDto> getCandidates(
        @PathVariable Long id,
        @AuthenticationPrincipal AuthPrincipal principal
    ) {
        return rankingService.getRankedCandidates(id, principal.getUserId());
    }
}

