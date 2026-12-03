package com.teamup.service;

import com.teamup.auth.model.UserAccount;
import com.teamup.auth.repository.UserAccountRepository;
import com.teamup.domain.Event;
import com.teamup.domain.Match;
import com.teamup.domain.Message;
import com.teamup.domain.Profile;
import com.teamup.domain.Swipe;
import com.teamup.dto.SwipeMatchChatDtos.MatchDto;
import com.teamup.dto.SwipeMatchChatDtos.SwipeRequest;
import com.teamup.dto.SwipeMatchChatDtos.SwipeResponse;
import com.teamup.repository.EventRepository;
import com.teamup.repository.MatchRepository;
import com.teamup.repository.MessageRepository;
import com.teamup.repository.ProfileRepository;
import com.teamup.repository.SwipeRepository;
import com.teamup.repository.UserBlockRepository;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SwipeMatchService {

    private final SwipeRepository swipeRepository;
    private final MatchRepository matchRepository;
    private final EventRepository eventRepository;
    private final UserAccountRepository userRepository;
    private final ProfileRepository profileRepository;
    private final MessageRepository messageRepository;
    private final UserBlockRepository blockRepository;

    public SwipeMatchService(
        SwipeRepository swipeRepository,
        MatchRepository matchRepository,
        EventRepository eventRepository,
        UserAccountRepository userRepository,
        ProfileRepository profileRepository,
        MessageRepository messageRepository,
        UserBlockRepository blockRepository
    ) {
        this.swipeRepository = swipeRepository;
        this.matchRepository = matchRepository;
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.messageRepository = messageRepository;
        this.blockRepository = blockRepository;
    }

    @Transactional
    public SwipeResponse recordSwipe(Long swiperId, SwipeRequest request) {
        if (swiperId.equals(request.targetUserId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot swipe on yourself");
        }
        eventRepository.findById(request.eventId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));

        UserAccount target = userRepository.findById(request.targetUserId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Target participant not found"));
        if (!target.isEnabled() || target.isSuspended()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Target participant is unavailable");
        }
        if (blockRepository.isBlockedEitherWay(swiperId, request.targetUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot interact with a blocked user");
        }

        Optional<Swipe> existing = swipeRepository.findByEventIdAndSwiperIdAndTargetId(
            request.eventId(), swiperId, request.targetUserId()
        );
        Swipe swipe;
        if (existing.isPresent()) {
            swipe = existing.get();
            if (swipe.getDirection() != request.direction()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "You already swiped " + swipe.getDirection() + " on this participant");
            }
        } else {
            swipe = swipeRepository.save(new Swipe(request.eventId(), swiperId, request.targetUserId(), request.direction()));
        }

        if (request.direction() == Swipe.Direction.PASS) {
            return new SwipeResponse(swipe.getId(), request.eventId(), request.targetUserId(), swipe.getDirection(), false, null);
        }

        boolean reciprocalLike = swipeRepository.existsByEventIdAndSwiperIdAndTargetIdAndDirection(
            request.eventId(), request.targetUserId(), swiperId, Swipe.Direction.LIKE
        );

        if (!reciprocalLike) {
            return new SwipeResponse(swipe.getId(), request.eventId(), request.targetUserId(), swipe.getDirection(), false, null);
        }

        Long low = Math.min(swiperId, request.targetUserId());
        Long high = Math.max(swiperId, request.targetUserId());

        Match match = matchRepository.findByEventIdAndUserLowIdAndUserHighId(request.eventId(), low, high)
            .orElseGet(() -> {
                try {
                    return matchRepository.saveAndFlush(new Match(request.eventId(), low, high));
                } catch (DataIntegrityViolationException concurrentInsert) {
                    return matchRepository.findByEventIdAndUserLowIdAndUserHighId(request.eventId(), low, high)
                        .orElseThrow(() -> concurrentInsert);
                }
            });

        return new SwipeResponse(swipe.getId(), request.eventId(), request.targetUserId(), swipe.getDirection(), true, match.getId());
    }

    @Transactional(readOnly = true)
    public List<MatchDto> getMyMatches(Long userId) {
        List<Match> matches = matchRepository.findActiveMatchesForUser(userId);
        if (matches.isEmpty()) {
            return List.of();
        }

        Set<Long> blockedIds = new HashSet<>(blockRepository.findAllBlockedCounterpartIds(userId));
        List<Match> visibleMatches = matches.stream()
            .filter(m -> !blockedIds.contains(m.getOtherUserId(userId)))
            .toList();

        Set<Long> partnerIds = visibleMatches.stream().map(m -> m.getOtherUserId(userId)).collect(Collectors.toSet());
        Set<Long> eventIds = visibleMatches.stream().map(Match::getEventId).collect(Collectors.toSet());

        Map<Long, Profile> profiles = profileRepository.findByUserIdIn(partnerIds).stream()
            .collect(Collectors.toMap(Profile::getUserId, Function.identity()));
        Map<Long, Event> events = eventRepository.findAllById(eventIds).stream()
            .collect(Collectors.toMap(Event::getId, Function.identity()));

        List<MatchDto> dtos = new ArrayList<>();
        for (Match m : visibleMatches) {
            Long partnerId = m.getOtherUserId(userId);
            Profile partner = profiles.get(partnerId);
            Event ev = events.get(m.getEventId());
            List<Message> msgs = messageRepository.findByMatchIdOrderBySentAtAscIdAsc(m.getId());
            Message last = msgs.isEmpty() ? null : msgs.get(msgs.size() - 1);

            dtos.add(new MatchDto(
                m.getId(),
                m.getEventId(),
                ev != null ? ev.getTitle() : "Hackathon #" + m.getEventId(),
                partnerId,
                partner != null ? partner.getFullName() : "Participant #" + partnerId,
                partner != null ? partner.getPrimaryRole() : "FULLSTACK",
                partner != null ? partner.getSkills() : Set.of(),
                partner != null ? partner.getTimezone() : "UTC+0",
                partner != null ? partner.getAvailabilityHours() : 6,
                m.getCreatedAt(),
                last != null ? last.getContent() : null,
                last != null ? last.getSentAt() : null
            ));
        }
        return dtos;
    }
}

