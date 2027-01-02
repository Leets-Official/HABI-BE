package com.leets8th.habi.domain.report.service;

import java.util.concurrent.TimeUnit;
import java.util.function.IntSupplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// 1시간마다 정리 작업 실행. 하나가 실패해도 나머지는 실행
// TODO 알림 기능이 만들어지면 실패했을 때 운영자에게 알림 (FN-OPS-05)
@Slf4j
@Component
@RequiredArgsConstructor
public class ReportCleanupJob {

    private final ReportDataCleaner reportDataCleaner;

    @Scheduled(initialDelay = 10, fixedDelay = 60, timeUnit = TimeUnit.MINUTES)
    public void cleanUp() {
        run("order inputs", reportDataCleaner::deleteLeftoverInputs);
        run("old logs", reportDataCleaner::deleteOldLogs);
    }

    private void run(String name, IntSupplier cleanup) {
        try {
            int count = cleanup.getAsInt();
            if (count > 0) {
                log.info("Cleaned up {}: count={}", name, count);
            }
        } catch (RuntimeException e) {
            log.error("Cleanup failed: {}, cause={}", name, e.getClass().getSimpleName());
        }
    }
}
