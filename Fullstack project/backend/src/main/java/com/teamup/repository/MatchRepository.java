package com.teamup.repository;

import com.teamup.domain.Match;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MatchRepository extends JpaRepository<Match, Long> {

    Optional<Match> findByEventIdAndUserLowIdAndUserHighId(Long eventId, Long userLowId, Long userHighId);

    @Query("""
        SELECT m FROM Match m
        WHERE m.active = true AND (m.userLowId = :userId OR m.userHighId = :userId)
        ORDER BY m.createdAt DESC
    """)
    List<Match> findActiveMatchesForUser(@Param("userId") Long userId);

    @Query("""
        SELECT m FROM Match m
        WHERE (m.userLowId = :a AND m.userHighId = :b)
           OR (m.userLowId = :b AND m.userHighId = :a)
    """)
    List<Match> findAllBetweenUsers(@Param("a") Long a, @Param("b") Long b);
}

