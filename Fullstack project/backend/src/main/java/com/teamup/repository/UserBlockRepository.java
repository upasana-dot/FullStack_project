package com.teamup.repository;

import com.teamup.domain.UserBlock;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserBlockRepository extends JpaRepository<UserBlock, Long> {

    Optional<UserBlock> findByBlockerIdAndBlockedId(Long blockerId, Long blockedId);

    List<UserBlock> findByBlockerIdOrderByCreatedAtDesc(Long blockerId);

    @Query("""
        SELECT CASE WHEN COUNT(b) > 0 THEN true ELSE false END
        FROM UserBlock b
        WHERE (b.blockerId = :a AND b.blockedId = :b)
           OR (b.blockerId = :b AND b.blockedId = :a)
    """)
    boolean isBlockedEitherWay(@Param("a") Long a, @Param("b") Long b);

    @Query("""
        SELECT CASE WHEN b.blockerId = :userId THEN b.blockedId ELSE b.blockerId END
        FROM UserBlock b
        WHERE b.blockerId = :userId OR b.blockedId = :userId
    """)
    List<Long> findAllBlockedCounterpartIds(@Param("userId") Long userId);
}

