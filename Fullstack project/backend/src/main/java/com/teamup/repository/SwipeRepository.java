package com.teamup.repository;

import com.teamup.domain.Swipe;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SwipeRepository extends JpaRepository<Swipe, Long> {
    Optional<Swipe> findByEventIdAndSwiperIdAndTargetId(Long eventId, Long swiperId, Long targetId);
    boolean existsByEventIdAndSwiperIdAndTargetIdAndDirection(
        Long eventId, Long swiperId, Long targetId, Swipe.Direction direction
    );
    List<Swipe> findByEventIdAndSwiperId(Long eventId, Long swiperId);
}

