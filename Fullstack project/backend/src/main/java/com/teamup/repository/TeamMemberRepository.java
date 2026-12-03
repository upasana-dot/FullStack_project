package com.teamup.repository;

import com.teamup.domain.TeamMember;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeamMemberRepository extends JpaRepository<TeamMember, Long> {
    List<TeamMember> findByTeamIdOrderByJoinedAtAsc(Long teamId);
    Optional<TeamMember> findByTeamIdAndUserId(Long teamId, Long userId);
    Optional<TeamMember> findByEventIdAndUserId(Long eventId, Long userId);
    List<TeamMember> findByUserId(Long userId);
    boolean existsByEventIdAndUserId(Long eventId, Long userId);
    boolean existsByTeamIdAndUserId(Long teamId, Long userId);
}

