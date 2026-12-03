package com.teamup.repository;

import com.teamup.domain.Team;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TeamRepository extends JpaRepository<Team, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Team t WHERE t.id = :id")
    Optional<Team> findByIdForUpdate(@Param("id") Long id);

    List<Team> findByEventIdOrderByCreatedAtDesc(Long eventId);
    List<Team> findByCaptainId(Long captainId);
    boolean existsByEventIdAndNameIgnoreCase(Long eventId, String name);
    boolean existsByCaptainId(Long captainId);
}

