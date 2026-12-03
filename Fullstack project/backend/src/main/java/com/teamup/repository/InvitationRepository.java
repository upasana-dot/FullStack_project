package com.teamup.repository;

import com.teamup.domain.Invitation;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvitationRepository extends JpaRepository<Invitation, Long> {
    List<Invitation> findByInviteeIdOrderByCreatedAtDesc(Long inviteeId);
    List<Invitation> findByTeamIdOrderByCreatedAtDesc(Long teamId);
    boolean existsByTeamIdAndInviteeIdAndStatus(Long teamId, Long inviteeId, Invitation.Status status);
}

