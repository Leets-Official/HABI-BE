package com.leets8th.habi.domain.report.repository;

import com.leets8th.habi.domain.report.entity.Report;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportRepository extends JpaRepository<Report, Long> {

    Optional<Report> findByPublicId(UUID publicId);

    Optional<Report> findByOrderId(Long orderId);
}
