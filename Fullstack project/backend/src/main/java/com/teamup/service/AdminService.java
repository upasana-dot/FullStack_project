package com.teamup.service;

import com.teamup.auth.dto.UserSummaryDto;
import com.teamup.auth.repository.UserAccountRepository;
import com.teamup.auth.service.AuthService;
import com.teamup.domain.Event;
import com.teamup.domain.Profile;
import com.teamup.domain.UserReport;
import com.teamup.dto.ProfileAndEventDtos.CreateEventRequest;
import com.teamup.dto.ProfileAndEventDtos.EventDto;
import com.teamup.dto.TeamAndSafetyDtos.AdminStatsDto;
import com.teamup.dto.TeamAndSafetyDtos.ReportDto;
import com.teamup.dto.TeamAndSafetyDtos.ResolveReportRequest;
import com.teamup.repository.EventRepository;
import com.teamup.repository.MatchRepository;
import com.teamup.repository.ProfileRepository;
import com.teamup.repository.TeamRepository;
import com.teamup.repository.UserReportRepository;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminService {

    private final EventRepository eventRepository;
    private final UserReportRepository reportRepository;
    private final UserAccountRepository userRepository;
    private final ProfileRepository profileRepository;
    private final MatchRepository matchRepository;
    private final TeamRepository teamRepository;
    private final AuthService authService;

    public AdminService(
        EventRepository eventRepository,
        UserReportRepository reportRepository,
        UserAccountRepository userRepository,
        ProfileRepository profileRepository,
        MatchRepository matchRepository,
        TeamRepository teamRepository,
        AuthService authService
    ) {
        this.eventRepository = eventRepository;
        this.reportRepository = reportRepository;
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.matchRepository = matchRepository;
        this.teamRepository = teamRepository;
        this.authService = authService;
    }

    @Transactional
    public EventDto createEvent(Long adminId, CreateEventRequest req) {
        if (req.endDate().isBefore(req.startDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End date cannot precede start date");
        }
        Event saved = eventRepository.save(new Event(
            req.title().trim(),
            req.description().trim(),
            req.theme().trim(),
            req.location().trim(),
            req.startDate(),
            req.endDate(),
            req.maxTeamSize(),
            adminId
        ));
        return new EventDto(
            saved.getId(), saved.getTitle(), saved.getDescription(), saved.getTheme(),
            saved.getLocation(), saved.getStartDate(), saved.getEndDate(),
            saved.getMaxTeamSize(), saved.isActive(), 0, false
        );
    }

    @Transactional(readOnly = true)
    public List<ReportDto> listReports() {
        List<UserReport> reports = reportRepository.findAllByOrderByCreatedAtDesc();
        Set<Long> userIds = new HashSet<>();
        reports.forEach(r -> {
            userIds.add(r.getReporterId());
            userIds.add(r.getReportedId());
        });
        Map<Long, Profile> profiles = profileRepository.findByUserIdIn(userIds).stream()
            .collect(Collectors.toMap(Profile::getUserId, Function.identity()));

        return reports.stream()
            .map(r -> new ReportDto(
                r.getId(),
                r.getReporterId(),
                profiles.containsKey(r.getReporterId()) ? profiles.get(r.getReporterId()).getFullName() : "User #" + r.getReporterId(),
                r.getReportedId(),
                profiles.containsKey(r.getReportedId()) ? profiles.get(r.getReportedId()).getFullName() : "User #" + r.getReportedId(),
                r.getMatchId(),
                r.getCategory(),
                r.getDescription(),
                r.getStatus(),
                r.getAdminNotes(),
                r.getCreatedAt(),
                r.getResolvedAt()
            ))
            .toList();
    }

    @Transactional
    public ReportDto resolveReport(Long reportId, ResolveReportRequest request) {
        UserReport report = reportRepository.findById(reportId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Report not found"));
        report.setStatus(request.status());
        report.setAdminNotes(request.adminNotes());
        if (request.status() == UserReport.Status.RESOLVED || request.status() == UserReport.Status.DISMISSED) {
            report.setResolvedAt(OffsetDateTime.now());
        }
        UserReport saved = reportRepository.save(report);

        if (Boolean.TRUE.equals(request.suspendReportedUser())) {
            authService.setSuspended(report.getReportedId(), true);
        }

        String reporterName = profileRepository.findById(saved.getReporterId()).map(Profile::getFullName).orElse("User #" + saved.getReporterId());
        String reportedName = profileRepository.findById(saved.getReportedId()).map(Profile::getFullName).orElse("User #" + saved.getReportedId());
        return new ReportDto(
            saved.getId(), saved.getReporterId(), reporterName, saved.getReportedId(), reportedName,
            saved.getMatchId(), saved.getCategory(), saved.getDescription(), saved.getStatus(),
            saved.getAdminNotes(), saved.getCreatedAt(), saved.getResolvedAt()
        );
    }

    @Transactional
    public UserSummaryDto setSuspended(Long userId, boolean suspended) {
        return authService.setSuspended(userId, suspended);
    }

    @Transactional(readOnly = true)
    public AdminStatsDto getStats() {
        return new AdminStatsDto(
            userRepository.count(),
            eventRepository.count(),
            matchRepository.count(),
            teamRepository.count(),
            reportRepository.countByStatus(UserReport.Status.OPEN)
        );
    }
}

