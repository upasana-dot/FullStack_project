package com.teamup.service;

import com.teamup.auth.repository.UserAccountRepository;
import com.teamup.domain.Match;
import com.teamup.domain.Profile;
import com.teamup.domain.UserBlock;
import com.teamup.domain.UserReport;
import com.teamup.dto.TeamAndSafetyDtos.BlockDto;
import com.teamup.dto.TeamAndSafetyDtos.BlockUserRequest;
import com.teamup.dto.TeamAndSafetyDtos.ReportDto;
import com.teamup.dto.TeamAndSafetyDtos.ReportUserRequest;
import com.teamup.repository.MatchRepository;
import com.teamup.repository.ProfileRepository;
import com.teamup.repository.UserBlockRepository;
import com.teamup.repository.UserReportRepository;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SafetyService {

    private final UserBlockRepository blockRepository;
    private final UserReportRepository reportRepository;
    private final UserAccountRepository userRepository;
    private final ProfileRepository profileRepository;
    private final MatchRepository matchRepository;

    public SafetyService(
        UserBlockRepository blockRepository,
        UserReportRepository reportRepository,
        UserAccountRepository userRepository,
        ProfileRepository profileRepository,
        MatchRepository matchRepository
    ) {
        this.blockRepository = blockRepository;
        this.reportRepository = reportRepository;
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.matchRepository = matchRepository;
    }

    @Transactional
    public BlockDto blockUser(Long blockerId, BlockUserRequest request) {
        if (blockerId.equals(request.blockedUserId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot block yourself");
        }
        if (!userRepository.existsById(request.blockedUserId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Target user not found");
        }

        UserBlock block = blockRepository.findByBlockerIdAndBlockedId(blockerId, request.blockedUserId())
            .orElseGet(() -> blockRepository.save(new UserBlock(blockerId, request.blockedUserId(), request.reason())));

        // Deactivate any existing matches between these two users immediately
        List<Match> matches = matchRepository.findAllBetweenUsers(blockerId, request.blockedUserId());
        for (Match m : matches) {
            if (m.isActive()) {
                m.setActive(false);
                matchRepository.save(m);
            }
        }

        String blockedName = profileRepository.findById(request.blockedUserId())
            .map(Profile::getFullName)
            .orElse("User #" + request.blockedUserId());
        return new BlockDto(block.getId(), block.getBlockedId(), blockedName, block.getReason(), block.getCreatedAt());
    }

    @Transactional
    public void unblockUser(Long blockerId, Long blockedUserId) {
        blockRepository.findByBlockerIdAndBlockedId(blockerId, blockedUserId)
            .ifPresent(blockRepository::delete);
    }

    @Transactional(readOnly = true)
    public List<BlockDto> getMyBlocks(Long blockerId) {
        List<UserBlock> blocks = blockRepository.findByBlockerIdOrderByCreatedAtDesc(blockerId);
        Set<Long> ids = blocks.stream().map(UserBlock::getBlockedId).collect(Collectors.toSet());
        Map<Long, Profile> profiles = profileRepository.findByUserIdIn(ids).stream()
            .collect(Collectors.toMap(Profile::getUserId, Function.identity()));

        return blocks.stream()
            .map(b -> new BlockDto(
                b.getId(),
                b.getBlockedId(),
                profiles.containsKey(b.getBlockedId()) ? profiles.get(b.getBlockedId()).getFullName() : "User #" + b.getBlockedId(),
                b.getReason(),
                b.getCreatedAt()
            ))
            .toList();
    }

    @Transactional
    public ReportDto submitReport(Long reporterId, ReportUserRequest request) {
        if (reporterId.equals(request.reportedUserId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot report yourself");
        }
        if (!userRepository.existsById(request.reportedUserId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Reported user not found");
        }

        UserReport saved = reportRepository.save(new UserReport(
            reporterId,
            request.reportedUserId(),
            request.matchId(),
            request.category().trim().toUpperCase(),
            request.description().trim()
        ));

        String reporterName = profileRepository.findById(reporterId).map(Profile::getFullName).orElse("User #" + reporterId);
        String reportedName = profileRepository.findById(request.reportedUserId()).map(Profile::getFullName).orElse("User #" + request.reportedUserId());
        return new ReportDto(
            saved.getId(),
            saved.getReporterId(),
            reporterName,
            saved.getReportedId(),
            reportedName,
            saved.getMatchId(),
            saved.getCategory(),
            saved.getDescription(),
            saved.getStatus(),
            saved.getAdminNotes(),
            saved.getCreatedAt(),
            saved.getResolvedAt()
        );
    }
}

