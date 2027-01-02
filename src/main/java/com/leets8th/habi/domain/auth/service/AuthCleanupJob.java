package com.leets8th.habi.domain.auth.service;

import com.leets8th.habi.domain.auth.repository.AuthDraftRepository;
import com.leets8th.habi.domain.auth.repository.LoginSessionRepository;
import java.time.OffsetDateTime;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// 초안에는 본인 생일이 들어 있으므로 만료되면 바로 지움
@Component
@RequiredArgsConstructor
public class AuthCleanupJob {

    private final AuthDraftRepository authDraftRepository;
    private final LoginSessionRepository loginSessionRepository;

    @Transactional
    @Scheduled(initialDelay = 1, fixedDelay = 1, timeUnit = TimeUnit.MINUTES)
    public void deleteExpired() {
        OffsetDateTime now = OffsetDateTime.now();
        authDraftRepository.deleteExpired(now);
        loginSessionRepository.deleteExpired(now);
    }
}
