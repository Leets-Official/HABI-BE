package com.leets8th.habi.domain.report.dto;

import com.leets8th.habi.domain.report.client.LlmRequest;
import java.util.List;

// 실행할 작업과 아직 만들지 못한 묶음들
public record GenerationTask(Long jobId, List<LlmRequest> requests) {
}
