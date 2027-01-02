package com.leets8th.habi.domain.report.repository;

import com.leets8th.habi.domain.report.entity.CostLog;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CostLogRepository extends JpaRepository<CostLog, Long> {

    List<CostLog> findByJobIdOrderById(Long jobId);
}
