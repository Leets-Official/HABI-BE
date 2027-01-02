package com.leets8th.habi.domain.report.service;

import com.leets8th.habi.domain.report.repository.CostLogRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// AI 비용 합계 (FN-OPS-04)
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CostSummaryService {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final CostLogRepository costLogRepository;

    // 한국 시간으로 그날 0시부터 다음 날 0시 전까지
    public BigDecimal dailyTotal(LocalDate date) {
        return costLogRepository.sumCostBetween(
                        date.atStartOfDay(SEOUL).toOffsetDateTime(),
                        date.plusDays(1).atStartOfDay(SEOUL).toOffsetDateTime())
                .orElse(BigDecimal.ZERO);
    }
}
