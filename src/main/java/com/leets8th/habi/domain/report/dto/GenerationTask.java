package com.leets8th.habi.domain.report.dto;

import com.leets8th.habi.domain.report.client.LlmRequest;
import java.math.BigDecimal;
import java.util.List;

// 실행할 작업과 아직 만들지 못한 묶음들
// costCapKrw: 이 주문의 비용 상한. spentKrw: 이 주문에 이미 쓴 비용
public record GenerationTask(Long jobId, List<LlmRequest> requests, BigDecimal costCapKrw, BigDecimal spentKrw) {
}
