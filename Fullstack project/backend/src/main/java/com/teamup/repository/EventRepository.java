package com.teamup.repository;

import com.teamup.domain.Event;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventRepository extends JpaRepository<Event, Long> {
    List<Event> findByActiveTrueOrderByStartDateAsc();
    List<Event> findAllByOrderByStartDateAsc();
}

