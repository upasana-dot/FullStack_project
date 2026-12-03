package com.teamup.service;

import com.teamup.auth.model.Role;
import com.teamup.auth.model.UserAccount;
import com.teamup.auth.repository.UserAccountRepository;
import com.teamup.auth.service.AuthService;
import com.teamup.domain.Event;
import com.teamup.domain.Invitation;
import com.teamup.domain.Profile;
import com.teamup.domain.Team;
import com.teamup.domain.TeamMember;
import com.teamup.dto.TeamAndSafetyDtos.*;
import com.teamup.repository.EventParticipantRepository;
import com.teamup.repository.EventRepository;
import com.teamup.repository.InvitationRepository;
import com.teamup.repository.ProfileRepository;
import com.teamup.repository.TeamMemberRepository;
import com.teamup.repository.TeamRepository;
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
public class TeamService {

    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final InvitationRepository invitationRepository;
    private final EventRepository eventRepository;
    private final EventParticipantRepository eventParticipantRepository;
    private final ProfileRepository profileRepository;
    private final UserAccountRepository userAccountRepository;
    private final UserBlockRepository blockRepository;
    private final AuthService authService;

    public TeamService(
        TeamRepository teamRepository,
        TeamMemberRepository teamMemberRepository,
        InvitationRepository invitationRepository,
        EventRepository eventRepository,
        EventParticipantRepository eventParticipantRepository,
        ProfileRepository profileRepository,
        UserAccountRepository userAccountRepository,
        UserBlockRepository blockRepository,
        AuthService authService
    ) {
        this.teamRepository = teamRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.invitationRepository = invitationRepository;
        this.eventRepository = eventRepository;
        this.eventParticipantRepository = eventParticipantRepository;
        this.profileRepository = profileRepository;
        this.userAccountRepository = userAccountRepository;
        this.blockRepository = blockRepository;
        this.authService = authService;
    }

    @Transactional
    public TeamDto createTeam(Long creatorId, CreateTeamRequest request) {
        Event event = eventRepository.findById(request.eventId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        if (!event.isActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event is not active");
        }
        if (teamMemberRepository.existsByEventIdAndUserId(event.getId(), creatorId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You already belong to a team in this hackathon");
        }
        if (teamRepository.existsByEventIdAndNameIgnoreCase(event.getId(), request.name().trim())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A team with that name already exists in this event");
        }

        int requestedMax = request.maxSize() == null ? event.getMaxTeamSize() : request.maxSize();
        int boundedMax = Math.min(requestedMax, event.getMaxTeamSize());
        if (boundedMax < 2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Team size must be at least 2");
        }

        Team team = teamRepository.save(new Team(
            event.getId(),
            request.name().trim(),
            request.description() == null ? "" : request.description().trim(),
            creatorId,
            boundedMax
        ));
        teamMemberRepository.save(new TeamMember(team.getId(), event.getId(), creatorId, TeamMember.TeamRole.CAPTAIN));
        authService.updateRole(creatorId, Role.CAPTAIN);

        return toTeamDto(team, event);
    }

    @Transactional(readOnly = true)
    public List<TeamDto> listTeams(Long eventId, Long currentUserId) {
        List<Team> teams;
        if (eventId != null) {
            teams = teamRepository.findByEventIdOrderByCreatedAtDesc(eventId);
        } else {
            Set<Long> myTeamIds = teamMemberRepository.findByUserId(currentUserId).stream()
                .map(TeamMember::getTeamId)
                .collect(Collectors.toSet());
            teams = myTeamIds.isEmpty() ? List.of() : teamRepository.findAllById(myTeamIds);
        }
        Map<Long, Event> events = eventRepository.findAllById(
            teams.stream().map(Team::getEventId).collect(Collectors.toSet())
        ).stream().collect(Collectors.toMap(Event::getId, Function.identity()));

        return teams.stream()
            .map(t -> toTeamDto(t, events.get(t.getEventId())))
            .toList();
    }

    @Transactional(readOnly = true)
    public TeamDto getTeam(Long teamId) {
        Team team = teamRepository.findById(teamId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found"));
        Event event = eventRepository.findById(team.getEventId()).orElse(null);
        return toTeamDto(team, event);
    }

    @Transactional
    public InvitationDto sendInvitation(Long teamId, Long inviterId, CreateInvitationRequest request) {
        Team team = teamRepository.findByIdForUpdate(teamId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found"));

        if (!team.getCaptainId().equals(inviterId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the team captain can send invitations");
        }
        if (inviterId.equals(request.inviteeId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot invite yourself");
        }
        if (!team.hasOpenSlot()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Team is already full (max size: " + team.getMaxSize() + ")");
        }

        UserAccount invitee = userAccountRepository.findById(request.inviteeId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitee not found"));
        if (!invitee.isEnabled() || invitee.isSuspended()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invitee account is unavailable");
        }
        if (blockRepository.isBlockedEitherWay(inviterId, request.inviteeId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot invite a blocked user");
        }
        if (teamMemberRepository.existsByEventIdAndUserId(team.getEventId(), request.inviteeId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Invitee is already on a team in this hackathon");
        }
        if (invitationRepository.existsByTeamIdAndInviteeIdAndStatus(team.getId(), request.inviteeId(), Invitation.Status.PENDING)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A pending invitation already exists for this participant");
        }

        Invitation saved = invitationRepository.save(new Invitation(
            team.getId(),
            team.getEventId(),
            inviterId,
            request.inviteeId(),
            request.message() == null ? "" : request.message().trim()
        ));
        return toInvitationDto(saved, team);
    }

    /**
     * Atomically accepts a team invitation using a PESSIMISTIC_WRITE lock on the Team row.
     * Guarantees concurrent invitation acceptances can never overfill maxSize.
     */
    @Transactional
    public TeamDto acceptInvitation(Long invitationId, Long inviteeId) {
        Invitation invitation = invitationRepository.findById(invitationId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found"));

        if (!invitation.getInviteeId().equals(inviteeId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This invitation is not addressed to you");
        }
        if (invitation.getStatus() != Invitation.Status.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Invitation has already been " + invitation.getStatus());
        }

        Team team = teamRepository.findByIdForUpdate(invitation.getTeamId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found"));

        if (blockRepository.isBlockedEitherWay(team.getCaptainId(), inviteeId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot join team due to a user block");
        }
        if (!team.hasOpenSlot()) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Team '" + team.getName() + "' is already full (" + team.getCurrentSize() + "/" + team.getMaxSize() + ")"
            );
        }
        if (teamMemberRepository.existsByEventIdAndUserId(team.getEventId(), inviteeId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You already belong to a team in this hackathon");
        }

        try {
            teamMemberRepository.saveAndFlush(new TeamMember(team.getId(), team.getEventId(), inviteeId, TeamMember.TeamRole.MEMBER));
            team.incrementSize();
            teamRepository.saveAndFlush(team);
            invitation.markResponded(Invitation.Status.ACCEPTED);
            invitationRepository.saveAndFlush(invitation);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Unable to join team due to constraint or concurrent membership", ex);
        }

        Event event = eventRepository.findById(team.getEventId()).orElse(null);
        return toTeamDto(team, event);
    }

    @Transactional
    public InvitationDto declineInvitation(Long invitationId, Long inviteeId) {
        Invitation invitation = invitationRepository.findById(invitationId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found"));
        if (!invitation.getInviteeId().equals(inviteeId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This invitation is not addressed to you");
        }
        if (invitation.getStatus() != Invitation.Status.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Invitation is no longer pending");
        }
        invitation.markResponded(Invitation.Status.DECLINED);
        Invitation saved = invitationRepository.save(invitation);
        Team team = teamRepository.findById(saved.getTeamId()).orElse(null);
        return toInvitationDto(saved, team);
    }

    @Transactional(readOnly = true)
    public List<InvitationDto> getMyInvitations(Long userId) {
        List<Invitation> list = invitationRepository.findByInviteeIdOrderByCreatedAtDesc(userId);
        return hydrateInvitations(list);
    }

    @Transactional(readOnly = true)
    public List<InvitationDto> getTeamInvitations(Long teamId, Long requesterId) {
        Team team = teamRepository.findById(teamId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found"));
        if (!teamMemberRepository.existsByTeamIdAndUserId(teamId, requesterId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only team members can inspect team invitations");
        }
        return hydrateInvitations(invitationRepository.findByTeamIdOrderByCreatedAtDesc(teamId));
    }

    @Transactional
    public TeamDto transferCaptaincy(Long teamId, Long actorUserId, boolean isAdmin, Long newCaptainId) {
        Team team = teamRepository.findByIdForUpdate(teamId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found"));

        if (!isAdmin && !team.getCaptainId().equals(actorUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the current captain or an admin can transfer captaincy");
        }
        if (team.getCaptainId().equals(newCaptainId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected user is already the team captain");
        }

        TeamMember newCaptainMember = teamMemberRepository.findByTeamIdAndUserId(teamId, newCaptainId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "New captain must be a member of the team"));

        Long oldCaptainId = team.getCaptainId();
        teamMemberRepository.findByTeamIdAndUserId(teamId, oldCaptainId)
            .ifPresent(oldMember -> {
                oldMember.setRoleInTeam(TeamMember.TeamRole.MEMBER);
                teamMemberRepository.save(oldMember);
            });

        newCaptainMember.setRoleInTeam(TeamMember.TeamRole.CAPTAIN);
        teamMemberRepository.save(newCaptainMember);

        team.setCaptainId(newCaptainId);
        teamRepository.saveAndFlush(team);

        authService.updateRole(newCaptainId, Role.CAPTAIN);
        if (!teamRepository.existsByCaptainId(oldCaptainId)) {
            authService.updateRole(oldCaptainId, Role.PARTICIPANT);
        }

        Event event = eventRepository.findById(team.getEventId()).orElse(null);
        return toTeamDto(team, event);
    }

    @Transactional
    public void leaveTeam(Long teamId, Long userId) {
        Team team = teamRepository.findByIdForUpdate(teamId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found"));

        TeamMember member = teamMemberRepository.findByTeamIdAndUserId(teamId, userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "You are not a member of this team"));

        if (team.getCaptainId().equals(userId)) {
            if (team.getCurrentSize() > 1) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Transfer captaincy to another teammate before leaving");
            }
            teamMemberRepository.delete(member);
            teamRepository.delete(team);
            if (!teamRepository.existsByCaptainId(userId)) {
                authService.updateRole(userId, Role.PARTICIPANT);
            }
            return;
        }

        teamMemberRepository.delete(member);
        team.decrementSize();
        teamRepository.save(team);
    }

    private TeamDto toTeamDto(Team team, Event event) {
        List<TeamMember> members = teamMemberRepository.findByTeamIdOrderByJoinedAtAsc(team.getId());
        Set<Long> userIds = members.stream().map(TeamMember::getUserId).collect(Collectors.toSet());
        userIds.add(team.getCaptainId());

        Map<Long, Profile> profiles = profileRepository.findByUserIdIn(userIds).stream()
            .collect(Collectors.toMap(Profile::getUserId, Function.identity()));

        List<TeamMemberDto> memberDtos = members.stream()
            .map(m -> {
                Profile p = profiles.get(m.getUserId());
                return new TeamMemberDto(
                    m.getUserId(),
                    p != null ? p.getFullName() : "User #" + m.getUserId(),
                    p != null ? p.getPrimaryRole() : "FULLSTACK",
                    p != null ? p.getSkills() : Set.of(),
                    m.getRoleInTeam(),
                    m.getJoinedAt()
                );
            })
            .toList();

        Profile cap = profiles.get(team.getCaptainId());
        return new TeamDto(
            team.getId(),
            team.getEventId(),
            event != null ? event.getTitle() : "Event #" + team.getEventId(),
            team.getName(),
            team.getDescription(),
            team.getCaptainId(),
            cap != null ? cap.getFullName() : "User #" + team.getCaptainId(),
            team.getMaxSize(),
            team.getCurrentSize(),
            memberDtos,
            team.getCreatedAt()
        );
    }

    private List<InvitationDto> hydrateInvitations(List<Invitation> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        Set<Long> teamIds = list.stream().map(Invitation::getTeamId).collect(Collectors.toSet());
        Set<Long> eventIds = list.stream().map(Invitation::getEventId).collect(Collectors.toSet());
        Set<Long> userIds = new HashSet<>();
        list.forEach(i -> {
            userIds.add(i.getInviterId());
            userIds.add(i.getInviteeId());
        });

        Map<Long, Team> teams = teamRepository.findAllById(teamIds).stream()
            .collect(Collectors.toMap(Team::getId, Function.identity()));
        Map<Long, Event> events = eventRepository.findAllById(eventIds).stream()
            .collect(Collectors.toMap(Event::getId, Function.identity()));
        Map<Long, Profile> profiles = profileRepository.findByUserIdIn(userIds).stream()
            .collect(Collectors.toMap(Profile::getUserId, Function.identity()));

        return list.stream().map(i -> {
            Team t = teams.get(i.getTeamId());
            Event e = events.get(i.getEventId());
            Profile inviter = profiles.get(i.getInviterId());
            Profile invitee = profiles.get(i.getInviteeId());
            return new InvitationDto(
                i.getId(),
                i.getTeamId(),
                t != null ? t.getName() : "Team #" + i.getTeamId(),
                i.getEventId(),
                e != null ? e.getTitle() : "Event #" + i.getEventId(),
                i.getInviterId(),
                inviter != null ? inviter.getFullName() : "User #" + i.getInviterId(),
                i.getInviteeId(),
                invitee != null ? invitee.getFullName() : "User #" + i.getInviteeId(),
                i.getStatus(),
                i.getMessage(),
                t != null ? t.getCurrentSize() : 0,
                t != null ? t.getMaxSize() : 4,
                i.getCreatedAt(),
                i.getRespondedAt()
            );
        }).toList();
    }

    private InvitationDto toInvitationDto(Invitation inv, Team team) {
        Event event = eventRepository.findById(inv.getEventId()).orElse(null);
        Profile inviter = profileRepository.findById(inv.getInviterId()).orElse(null);
        Profile invitee = profileRepository.findById(inv.getInviteeId()).orElse(null);
        return new InvitationDto(
            inv.getId(),
            inv.getTeamId(),
            team != null ? team.getName() : "Team #" + inv.getTeamId(),
            inv.getEventId(),
            event != null ? event.getTitle() : "Event #" + inv.getEventId(),
            inv.getInviterId(),
            inviter != null ? inviter.getFullName() : "User #" + inv.getInviterId(),
            inv.getInviteeId(),
            invitee != null ? invitee.getFullName() : "User #" + inv.getInviteeId(),
            inv.getStatus(),
            inv.getMessage(),
            team != null ? team.getCurrentSize() : 0,
            team != null ? team.getMaxSize() : 4,
            inv.getCreatedAt(),
            inv.getRespondedAt()
        );
    }
}

