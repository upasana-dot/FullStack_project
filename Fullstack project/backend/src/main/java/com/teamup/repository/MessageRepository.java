package com.teamup.repository;

import com.teamup.domain.Message;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageRepository extends JpaRepository<Message, Long> {
    List<Message> findByMatchIdOrderBySentAtAscIdAsc(Long matchId);
}

