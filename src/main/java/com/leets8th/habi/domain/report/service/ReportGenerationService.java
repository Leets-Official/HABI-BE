package com.leets8th.habi.domain.report.service;

import com.leets8th.habi.domain.report.client.LlmClient;
import com.leets8th.habi.domain.report.entity.GenerationChunk;
import com.leets8th.habi.domain.report.entity.GenerationJob;
import com.leets8th.habi.domain.report.enums.ReportPlan;
import com.leets8th.habi.domain.report.repository.GenerationChunkRepository;
import com.leets8th.habi.domain.report.repository.GenerationJobRepository;
import com.leets8th.habi.domain.report.repository.GenerationSource;
import com.leets8th.habi.domain.report.repository.GenerationSourceRepository;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

// 생성 작업 등록 (FN-GEN-01). 결제 승인 처리와 이용권 사용에서 호출
@Service
@RequiredArgsConstructor
public class ReportGenerationService {

    private static final String PROMPT_VERSION = "0.1";

    private final GenerationSourceRepository sourceRepository;
    private final GenerationJobRepository jobRepository;
    private final GenerationChunkRepository chunkRepository;
    private final LlmClient llmClient;

    // 작업을 등록만 하고 바로 끝남. 실제 생성은 ReportGenerationWorker가 따로 실행
    // 주문·권리와 함께 저장되어야 하므로, 부르는 쪽의 트랜잭션 안에서만 실행됨(MANDATORY)
    // 이미 작업이 있으면 새로 만들지 않고 그 작업의 ID를 돌려줌. 실패한 작업의 재시도는 여기서 하지 않음
    @Transactional(propagation = Propagation.MANDATORY)
    public Long requestGeneration(Long orderId) {
        if (!sourceRepository.lockOrder(orderId)) {
            throw new IllegalStateException("주문이 없습니다. orderId=" + orderId);
        }
        return jobRepository.findFirstByOrderIdOrderByIdDesc(orderId)
                .map(GenerationJob::getId)
                .orElseGet(() -> register(orderId));
    }

    private Long register(Long orderId) {
        GenerationSource source = sourceRepository.findByOrderId(orderId)
                .orElseThrow(() -> new IllegalStateException("주문 입력값이 없습니다. orderId=" + orderId));
        ReportPlan plan = ReportPlan.valueOf(source.productCode());

        Long jobId = jobRepository.save(
                new GenerationJob(orderId, source.ruleVersion(), PROMPT_VERSION, llmClient.model())).getId();
        chunkRepository.saveAll(IntStream.rangeClosed(1, plan.getChunkCount())
                .mapToObj(seq -> new GenerationChunk(jobId, seq))
                .toList());
        return jobId;
    }
}
