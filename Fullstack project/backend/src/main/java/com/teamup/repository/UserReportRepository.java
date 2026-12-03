package com.teamup.repository;

import com.teamup.domain.UserReport;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserReportRepository extends JpaRepository<UserReport, Long> {
    List<UserReport> findAllByOrderByCreatedAtDesc();
    List<UserReport> findByStatusOrderByCreatedAtDesc(UserReport.Status status);
    long countByStatus(UserReport.Status status);
}

