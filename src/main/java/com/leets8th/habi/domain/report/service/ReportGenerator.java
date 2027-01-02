package com.leets8th.habi.domain.report.service;

import com.leets8th.habi.domain.report.client.LlmClient;
import com.leets8th.habi.domain.report.client.LlmRequest;
import com.leets8th.habi.domain.report.dto.GenerationTask;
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

    public void run(Long jobId) {
        try {
            GenerationTask task = generationStore.start(jobId);
            generateChunks(task);
            // 서버가 꺼지는 중이면 끝내지 않고 둠. 다시 켜지면 남은 묶음부터 이어서 함
            if (Thread.currentThread().isInterrupted()) {
                return;
            }
            generationStore.finish(jobId);
        } catch (RuntimeException e) {
            if (Thread.currentThread().isInterrupted()) {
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

    // 한 묶음이 실패해도 다른 묶음의 결과는 남김
    private void generateChunk(Long jobId, LlmRequest request) {
        try {
            generationStore.completeChunk(jobId, request.seq(), llmClient.generate(request));
        } catch (RuntimeException e) {
            log.warn("Chunk generation failed: jobId={}, seq={}, cause={}",
                    jobId, request.seq(), e.getClass().getSimpleName());
            generationStore.failChunk(jobId, request.seq());
        }
    }
}
