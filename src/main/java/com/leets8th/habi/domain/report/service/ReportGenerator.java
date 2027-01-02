package com.leets8th.habi.domain.report.service;

import com.leets8th.habi.domain.report.client.LlmClient;
import com.leets8th.habi.domain.report.client.LlmRequest;
import com.leets8th.habi.domain.report.client.LlmResponse;
import com.leets8th.habi.domain.report.dto.GenerationTask;
import com.leets8th.habi.domain.report.validation.ChunkValidator;
import com.leets8th.habi.domain.report.validation.ValidationFailure;
import com.leets8th.habi.domain.report.validation.ValidationRule;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

// 생성 작업 1건을 처음부터 끝까지 실행. AI 호출이 오래 걸리므로 여기에는 @Transactional을 붙이지 않음
// 예외 메시지에 분석값이나 리포트 내용이 섞일 수 있어, 로그에는 예외 종류만 남김
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportGenerator {

    private final GenerationStore generationStore;
    private final LlmClient llmClient;
    private final ChunkValidator chunkValidator;

    public void run(Long jobId) {
        try {
            GenerationTask task = generationStore.start(jobId);
            generateChunks(task);
            // 서버가 꺼지는 중이면 끝내지 않고 둠. 다시 켜지면 남은 묶음부터 이어서 함
            while (!isStopping()) {
                generationStore.startVerifying(jobId);
                Optional<LlmRequest> rewrite = generationStore.finish(jobId);
                if (rewrite.isEmpty()) {
                    return;
                }
                generateChunk(jobId, rewrite.get());
            }
        } catch (RuntimeException e) {
            if (isStopping()) {
                return;
            }
            log.error("Report generation failed: jobId={}, cause={}", jobId, e.getClass().getSimpleName());
            generationStore.fail(jobId);
        }
    }

    // 묶음들을 동시에 생성하고 모두 끝날 때까지 기다림 (FN-GEN-02)
    private void generateChunks(GenerationTask task) {
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (LlmRequest request : task.requests()) {
                executor.execute(() -> generateChunk(task.jobId(), request));
            }
        }
    }

    // 검사를 통과할 때까지 만듦. 재시도 횟수(묶음당 2번)를 다 쓰면 실패로 남기고, 다른 묶음의 결과는 유지
    private void generateChunk(Long jobId, LlmRequest request) {
        LlmRequest current = request;
        boolean forbiddenBefore = false;
        while (!isStopping()) {
            Optional<ValidationFailure> failure;
            try {
                LlmResponse response = llmClient.generate(current);
                failure = chunkValidator.validate(current.plan(), current.seq(), response.content());
                if (failure.isEmpty()) {
                    generationStore.completeChunk(jobId, current.seq(), response);
                    return;
                }
            } catch (RuntimeException e) {
                if (isStopping()) {
                    return;
                }
                log.warn("Chunk generation failed: jobId={}, seq={}, cause={}",
                        jobId, current.seq(), e.getClass().getSimpleName());
                failure = Optional.empty();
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

    private boolean isStopping() {
        return Thread.currentThread().isInterrupted();
    }
}
