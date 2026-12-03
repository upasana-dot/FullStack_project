package com.teamup.repository;

import com.teamup.domain.Profile;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProfileRepository extends JpaRepository<Profile, Long> {
    List<Profile> findByUserIdIn(Collection<Long> userIds);
}

