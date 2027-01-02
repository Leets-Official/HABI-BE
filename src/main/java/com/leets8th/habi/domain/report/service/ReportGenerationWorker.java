package com.leets8th.habi.domain.report.service;

import com.leets8th.habi.domain.report.entity.GenerationJob;
import com.leets8th.habi.domain.report.repository.GenerationJobRepository;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// 끝나지 않은 작업을 하나씩 꺼내 실행. 기본은 꺼져 있고 habi.report.worker-enabled=true일 때만 동작
// 작업 상태가 DB에 있으므로 서버가 다시 켜지면 RUNNING으로 남은 작업도 이어서 함
// 서버를 1대만 띄우는 것을 전제로 함. 여러 대면 같은 작업을 동시에 실행하지 않도록 잠금이 필요
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "habi.report.worker-enabled", havingValue = "true")
public class ReportGenerationWorker {

    private final GenerationJobRepository jobRepository;
    private final ReportGenerator reportGenerator;

    @Scheduled(fixedDelay = 2, timeUnit = TimeUnit.SECONDS)
    public void runNext() {
        jobRepository.findFirstByFinishedAtIsNullOrderById()
                .map(GenerationJob::getId)
                .ifPresent(reportGenerator::run);
    }
}
