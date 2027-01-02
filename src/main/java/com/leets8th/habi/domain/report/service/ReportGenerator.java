package com.leets8th.habi.domain.report.service;

import com.leets8th.habi.domain.report.client.LlmRequest;
import com.leets8th.habi.domain.report.dto.GenerationTask;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

// 생성 작업 1건을 처음부터 끝까지 실행. AI 호출이 오래 걸리므로 여기에는 @Transactional을 붙이지 않음
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportGenerator {

    private final GenerationStore generationStore;
    private final ChunkGenerator chunkGenerator;

    public void run(Long jobId) {
        try {
            GenerationTask task = generationStore.start(jobId);
            CostBudget budget = new CostBudget(task.costCapKrw(), task.spentKrw());
            generateChunks(task, budget);
            // 서버가 꺼지는 중이면 끝내지 않고 둠. 다시 켜지면 남은 묶음부터 이어서 함
            while (!ChunkGenerator.isStopping()) {
                generationStore.startVerifying(jobId);
                Optional<LlmRequest> rewrite = generationStore.finish(jobId, budget.isCapHit());
                if (rewrite.isEmpty()) {
                    return;
                }
                chunkGenerator.generate(jobId, rewrite.get(), budget);
            }
        } catch (RuntimeException e) {
            if (ChunkGenerator.isStopping()) {
                return;
            }
            // 예외 메시지에 리포트 내용이 섞일 수 있어 종류만 남김
            log.error("Report generation failed: jobId={}, cause={}", jobId, e.getClass().getSimpleName());
            generationStore.fail(jobId);
        }
    }

    // 묶음들을 동시에 생성하고 모두 끝날 때까지 기다림 (FN-GEN-02)
    private void generateChunks(GenerationTask task, CostBudget budget) {
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (LlmRequest request : task.requests()) {
                executor.execute(() -> chunkGenerator.generate(task.jobId(), request, budget));
            }
        }
    }
}
