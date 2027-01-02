package com.leets8th.habi.domain.report.service;

import com.leets8th.habi.domain.report.config.ReportProperties;
import com.leets8th.habi.domain.report.repository.CostLogRepository;
import com.leets8th.habi.domain.report.repository.GenerationChunkRepository;
import com.leets8th.habi.domain.report.repository.GenerationJobRepository;
import com.leets8th.habi.domain.report.repository.OrderInputRepository;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 필요 없어진 개인정보와 오래된 기록 삭제 (FN-OPS-05)
@Service
@RequiredArgsConstructor
@Transactional
public class ReportDataCleaner {

    private final OrderInputRepository orderInputRepository;
    private final GenerationChunkRepository chunkRepository;
    private final GenerationJobRepository jobRepository;
    private final CostLogRepository costLogRepository;
    private final ReportProperties properties;

    // 주문의 생일, 분석값과 만들다 만 묶음의 글을 지움. 여러 번 불러도 괜찮음
    // 리포트가 완성되면 자동으로 호출됨. 환불했거나 주문을 실패로 닫을 때는 주문 쪽에서 호출
    // 생성 중에 지우면 그 작업은 리포트를 저장하지 못하고 실패로 끝남
    public void deleteInput(Long orderId) {
        orderInputRepository.deleteByOrderId(orderId);
        chunkRepository.clearContentByOrderId(orderId);
    }

    // 제때 지우지 못하고 남은 입력값 정리. 지운 주문 수를 돌려줌
    public int deleteLeftoverInputs() {
        List<Long> orderIds = orderInputRepository.findLeftoverOrderIds(
                OffsetDateTime.now().minusDays(properties.expiredInputDays()));
        orderIds.forEach(this::deleteInput);
        return orderIds.size();
    }

    // 보관 기간이 지난 비용·생성 기록 정리. 지운 비용 기록과 작업 수를 돌려줌
    public int deleteOldLogs() {
        OffsetDateTime before = OffsetDateTime.now().minusDays(properties.logRetentionDays());
        int costLogs = costLogRepository.deleteCreatedBefore(before);
        return costLogs + jobRepository.deleteFinishedBefore(before);
    }
}
