package com.teamup.service;

import com.teamup.auth.model.UserAccount;
import com.teamup.auth.repository.UserAccountRepository;
import com.teamup.domain.Event;
import com.teamup.domain.EventParticipant;
import com.teamup.domain.Profile;
import com.teamup.domain.Swipe;
import com.teamup.domain.Team;
import com.teamup.domain.TeamMember;
import com.teamup.dto.ProfileAndEventDtos.CandidateDto;
import com.teamup.dto.ProfileAndEventDtos.CandidateExplanationBreakdown;
import com.teamup.repository.EventParticipantRepository;
import com.teamup.repository.EventRepository;
import com.teamup.repository.ProfileRepository;
import com.teamup.repository.SwipeRepository;
import com.teamup.repository.TeamMemberRepository;
import com.teamup.repository.TeamRepository;
import com.teamup.repository.UserBlockRepository;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Ranks hackathon candidates by complementary skills, availability/timezone overlap,
 * role synergy, and participation mode, returning a human-readable explanation per candidate.
 */
@Service
public class CandidateRankingService {

    private static final Map<String, Set<String>> COMPLEMENTARY_ROLES = Map.of(
        "BACKEND", Set.of("FRONTEND", "DESIGN", "ML_AI", "DEVOPS", "MOBILE", "PRODUCT"),
        "FRONTEND", Set.of("BACKEND", "DESIGN", "ML_AI", "DEVOPS", "PRODUCT"),
        "ML_AI", Set.of("BACKEND", "FRONTEND", "DESIGN", "DEVOPS", "PRODUCT"),
        "DESIGN", Set.of("FRONTEND", "BACKEND", "MOBILE", "ML_AI", "FULLSTACK"),
        "DEVOPS", Set.of("BACKEND", "FRONTEND", "ML_AI", "FULLSTACK"),
        "MOBILE", Set.of("BACKEND", "DESIGN", "ML_AI", "DEVOPS"),
        "FULLSTACK", Set.of("DESIGN", "ML_AI", "DEVOPS", "MOBILE", "PRODUCT"),
        "PRODUCT", Set.of("BACKEND", "FRONTEND", "ML_AI", "DESIGN", "FULLSTACK")
    );

    private final EventRepository eventRepository;
    private final EventParticipantRepository participantRepository;
    private final ProfileRepository profileRepository;
    private final UserAccountRepository userRepository;
    private final SwipeRepository swipeRepository;
    private final UserBlockRepository blockRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final TeamRepository teamRepository;

    public CandidateRankingService(
        EventRepository eventRepository,
        EventParticipantRepository participantRepository,
        ProfileRepository profileRepository,
        UserAccountRepository userRepository,
        SwipeRepository swipeRepository,
        UserBlockRepository blockRepository,
        TeamMemberRepository teamMemberRepository,
        TeamRepository teamRepository
    ) {
        this.eventRepository = eventRepository;
        this.participantRepository = participantRepository;
        this.profileRepository = profileRepository;
        this.userRepository = userRepository;
        this.swipeRepository = swipeRepository;
        this.blockRepository = blockRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.teamRepository = teamRepository;
    }

    @Transactional(readOnly = true)
    public List<CandidateDto> getRankedCandidates(Long eventId, Long currentUserId) {
        Event event = eventRepository.findById(eventId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        if (!event.isActive()) {
            return List.of();
        }

        Profile me = profileRepository.findById(currentUserId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Current user profile not found"));

        Set<Long> alreadySwiped = swipeRepository.findByEventIdAndSwiperId(eventId, currentUserId).stream()
            .map(Swipe::getTargetId)
            .collect(Collectors.toSet());

        Set<Long> blockedIds = new HashSet<>(blockRepository.findAllBlockedCounterpartIds(currentUserId));

        List<Long> participantIds = participantRepository.findByIdEventId(eventId).stream()
            .map(EventParticipant::getUserId)
            .filter(uid -> !uid.equals(currentUserId))
            .filter(uid -> !alreadySwiped.contains(uid))
            .filter(uid -> !blockedIds.contains(uid))
            .toList();

        if (participantIds.isEmpty()) {
            return List.of();
        }

        Map<Long, UserAccount> activeAccounts = userRepository.findAllById(participantIds).stream()
            .filter(u -> u.isEnabled() && !u.isSuspended())
            .collect(Collectors.toMap(UserAccount::getId, Function.identity()));

        Map<Long, Profile> profiles = profileRepository.findByUserIdIn(activeAccounts.keySet()).stream()
            .collect(Collectors.toMap(Profile::getUserId, Function.identity()));

        Map<Long, String> teamNamesById = teamRepository.findByEventIdOrderByCreatedAtDesc(eventId).stream()
            .collect(Collectors.toMap(Team::getId, Team::getName));

        Map<Long, String> userTeamNameMap = new HashMap<>();
        for (Long uid : activeAccounts.keySet()) {
            teamMemberRepository.findByEventIdAndUserId(eventId, uid)
                .ifPresent(tm -> userTeamNameMap.put(uid, teamNamesById.get(tm.getTeamId())));
        }

        Long myTeamId = teamMemberRepository.findByEventIdAndUserId(eventId, currentUserId)
            .map(TeamMember::getTeamId)
            .orElse(null);

        List<CandidateDto> ranked = new ArrayList<>();
        for (Long candidateId : activeAccounts.keySet()) {
            Profile candidate = profiles.get(candidateId);
            if (candidate == null) {
                continue;
            }
            // Skip users already on the current user's own team
            Optional<TeamMember> candidateTeam = teamMemberRepository.findByEventIdAndUserId(eventId, candidateId);
            if (myTeamId != null && candidateTeam.isPresent() && myTeamId.equals(candidateTeam.get().getTeamId())) {
                continue;
            }

            boolean likedMe = swipeRepository.existsByEventIdAndSwiperIdAndTargetIdAndDirection(
                eventId, candidateId, currentUserId, Swipe.Direction.LIKE
            );

            ranked.add(scoreAndExplain(me, candidate, likedMe, userTeamNameMap.get(candidateId)));
        }

        ranked.sort(
            Comparator.comparingInt(CandidateDto::matchScore).reversed()
                .thenComparing(CandidateDto::likedYouAlready, Comparator.reverseOrder())
                .thenComparing(CandidateDto::fullName)
        );
        return ranked;
    }

    private CandidateDto scoreAndExplain(Profile me, Profile candidate, boolean likedMe, String currentTeamName) {
        Set<String> mySkillsLower = me.getSkills().stream()
            .map(s -> s.trim().toLowerCase())
            .collect(Collectors.toSet());

        List<String> complementarySkills = new ArrayList<>();
        List<String> sharedSkills = new ArrayList<>();
        for (String skill : candidate.getSkills()) {
            if (mySkillsLower.contains(skill.trim().toLowerCase())) {
                sharedSkills.add(skill);
            } else {
                complementarySkills.add(skill);
            }
        }

        // 1. Complementary skills (up to 40 pts) + light shared-stack glue (up to 10 pts)
        int complementaryScore = Math.min(40, complementarySkills.size() * 10);
        int sharedGlueScore = Math.min(10, sharedSkills.size() * 5);

        // 2. Role synergy (up to 22 pts)
        String myRole = normalize(me.getPrimaryRole());
        String theirRole = normalize(candidate.getPrimaryRole());
        int roleScore;
        String roleSynergyText;
        if (!myRole.equals(theirRole) && COMPLEMENTARY_ROLES.getOrDefault(myRole, Set.of()).contains(theirRole)) {
            roleScore = 22;
            roleSynergyText = theirRole + " pairs strongly with your " + myRole + " focus";
        } else if (!myRole.equals(theirRole)) {
            roleScore = 15;
            roleSynergyText = "Cross-functional " + theirRole + " + " + myRole + " pairing";
        } else {
            roleScore = 8;
            roleSynergyText = "Shared " + theirRole + " specialization";
        }

        // 3. Availability & Timezone overlap (up to 20 pts)
        int minHours = Math.min(me.getAvailabilityHours(), candidate.getAvailabilityHours());
        int maxHours = Math.max(me.getAvailabilityHours(), candidate.getAvailabilityHours());
        double tzDiff = Math.abs(parseUtcOffsetHours(me.getTimezone()) - parseUtcOffsetHours(candidate.getTimezone()));
        int availabilityScore = Math.min(12, minHours * 2);
        int tzScore = tzDiff <= 1.5 ? 8 : (tzDiff <= 4.0 ? 5 : 2);
        String availabilityText = String.format(
            "%dh/day overlap (%s vs %s, ~%.1fh tz delta)",
            minHours, me.getTimezone(), candidate.getTimezone(), tzDiff
        );
        if (maxHours >= 8 && minHours >= 6) {
            availabilityText = minHours + "h/day shared sprint availability (" + candidate.getTimezone() + ")";
        }

        // 4. Mode compatibility (up to 8 pts)
        String myMode = normalize(me.getPreferredMode());
        String theirMode = normalize(candidate.getPreferredMode());
        int modeScore;
        String modeText;
        if (myMode.equals(theirMode) || "HYBRID".equals(myMode) || "HYBRID".equals(theirMode)) {
            modeScore = 8;
            modeText = "Compatible " + theirMode.toLowerCase().replace('_', '-') + " collaboration";
        } else {
            modeScore = 3;
            modeText = "Different mode (" + theirMode.toLowerCase().replace('_', '-') + ")";
        }

        int totalScore = Math.max(15, Math.min(99, complementaryScore + sharedGlueScore + roleScore + availabilityScore + tzScore + modeScore));

        String compPreview = complementarySkills.isEmpty()
            ? "cross-team support"
            : String.join(", ", complementarySkills.stream().limit(3).toList());
        String explanation = String.format(
            "%d%% match: Brings complementary %s (%s) with %s.",
            totalScore,
            theirRole,
            compPreview,
            availabilityText.toLowerCase()
        );

        return new CandidateDto(
            candidate.getUserId(),
            candidate.getFullName(),
            candidate.getHeadline(),
            candidate.getBio(),
            candidate.getPrimaryRole(),
            candidate.getAvailabilityHours(),
            candidate.getTimezone(),
            candidate.getExperienceLevel(),
            candidate.getPreferredMode(),
            candidate.getGithubUrl(),
            candidate.getPortfolioUrl(),
            candidate.getSkills(),
            totalScore,
            explanation,
            new CandidateExplanationBreakdown(
                complementarySkills,
                sharedSkills,
                roleSynergyText,
                availabilityText,
                modeText
            ),
            likedMe,
            currentTeamName
        );
    }

    private static String normalize(String value) {
        return value == null ? "FULLSTACK" : value.trim().toUpperCase();
    }

    private static double parseUtcOffsetHours(String tz) {
        if (tz == null || !tz.toUpperCase().startsWith("UTC")) {
            return 0.0;
        }
        String rest = tz.substring(3).trim();
        if (rest.isEmpty() || "0".equals(rest) || "+0".equals(rest) || "-0".equals(rest)) {
            return 0.0;
        }
        try {
            if (rest.contains(":")) {
                String[] parts = rest.split(":");
                double hours = Double.parseDouble(parts[0]);
                double mins = Double.parseDouble(parts[1]) / 60.0;
                return hours >= 0 ? hours + mins : hours - mins;
            }
            return Double.parseDouble(rest);
        } catch (NumberFormatException ignored) {
            return 0.0;
        }
    }
}

