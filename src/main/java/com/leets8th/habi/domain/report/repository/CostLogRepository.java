package com.leets8th.habi.domain.report.repository;

import com.leets8th.habi.domain.report.entity.CostLog;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CostLogRepository extends JpaRepository<CostLog, Long> {

    List<CostLog> findByJobIdOrderById(Long jobId);

    // from 이상 to 미만. 기록이 없으면 비어 있음
    @Query("select sum(c.costKrw) from CostLog c where c.createdAt >= :from and c.createdAt < :to")
    Optional<BigDecimal> sumCostBetween(OffsetDateTime from, OffsetDateTime to);

    @Modifying
    @Query("delete from CostLog c where c.createdAt < :before")
    int deleteCreatedBefore(OffsetDateTime before);
}
