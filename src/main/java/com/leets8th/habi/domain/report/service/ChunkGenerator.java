package com.leets8th.habi.domain.report.service;

import com.leets8th.habi.domain.report.client.LlmClient;
import com.leets8th.habi.domain.report.client.LlmRequest;
import com.leets8th.habi.domain.report.client.LlmResponse;
import com.leets8th.habi.domain.report.dto.LlmCall;
import com.leets8th.habi.domain.report.enums.ValidationResult;
import com.leets8th.habi.domain.report.validation.ChunkValidator;
import com.leets8th.habi.domain.report.validation.ValidationFailure;
import com.leets8th.habi.domain.report.validation.ValidationRule;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

// 묶음 1개를 검사에 통과할 때까지 만듦. AI 호출이 오래 걸리므로 여기에는 @Transactional을 붙이지 않음
// 재시도 횟수(묶음당 2번)나 비용 상한에 닿으면 실패로 남김
// 예외 메시지에 분석값이나 리포트 내용이 섞일 수 있어, 로그에는 예외 종류만 남김
@Slf4j
@Service
@RequiredArgsConstructor
public class ChunkGenerator {

    private final GenerationStore generationStore;
    private final LlmClient llmClient;
    private final ChunkValidator chunkValidator;

    void generate(Long jobId, LlmRequest request, CostBudget budget) {
        LlmRequest current = request;
        boolean forbiddenBefore = false;
        while (!isStopping()) {
            BigDecimal maxCost = llmClient.maxCostKrw(current);
            if (!budget.reserve(maxCost)) {
                log.warn("Cost cap reached: jobId={}, seq={}", jobId, current.seq());
                generationStore.failChunk(jobId, current.seq());
                return;
            }

            long startedAt = System.nanoTime();
            LlmResponse response = call(jobId, current);
            int durationMs = (int) TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
            budget.settle(maxCost, response == null ? BigDecimal.ZERO : response.costKrw());
            if (response == null && isStopping()) {
                return;
            }

            Optional<ValidationFailure> failure = response == null ? Optional.empty()
                    : chunkValidator.validate(current.plan(), current.seq(), response.content());
            generationStore.recordCall(jobId, new LlmCall(
                    current, response, llmClient.model(), durationMs, resultOf(response, failure)));
            if (response != null && failure.isEmpty() && save(jobId, current, response)) {
                return;
            }

            if (failure.isPresent()) {
                ValidationFailure found = failure.get();
                log.warn("Chunk validation failed: jobId={}, seq={}, rule={}, chapter={}",
                        jobId, current.seq(), found.rule(), found.chapterId());
                // 금지 표현은 두 번째에도 걸리면 더 시도하지 않음
                if (found.rule() == ValidationRule.FORBIDDEN && forbiddenBefore) {
                    generationStore.failChunk(jobId, current.seq());
                    return;
                }
                forbiddenBefore |= found.rule() == ValidationRule.FORBIDDEN;
                current = request.rewrite(found.toPrompt());
            }
            if (!generationStore.retryChunk(jobId, current.seq())) {
                return;
            }
        }
    }

    // 응답을 받지 못하면 null
    private LlmResponse call(Long jobId, LlmRequest request) {
        try {
            return llmClient.generate(request);
        } catch (RuntimeException e) {
            log.warn("LLM call failed: jobId={}, seq={}, cause={}",
                    jobId, request.seq(), e.getClass().getSimpleName());
            return null;
        }
    }

    // 검사를 통과해도 DB가 받지 못하는 글자가 있으면 저장에 실패할 수 있음. 이때도 다시 만듦
    private boolean save(Long jobId, LlmRequest request, LlmResponse response) {
        try {
            generationStore.completeChunk(jobId, request.seq(), response);
            return true;
        } catch (RuntimeException e) {
            log.warn("Chunk save failed: jobId={}, seq={}, cause={}",
                    jobId, request.seq(), e.getClass().getSimpleName());
            return false;
        }
    }

    private ValidationResult resultOf(LlmResponse response, Optional<ValidationFailure> failure) {
        if (response == null) {
            return null;
        }
        return failure.isEmpty() ? ValidationResult.PASS : ValidationResult.FAIL;
    }

    // 서버가 꺼지는 중이면 true. 작업을 끝내지 않고 두면 다시 켜질 때 이어서 함
    static boolean isStopping() {
        return Thread.currentThread().isInterrupted();
    }
}
