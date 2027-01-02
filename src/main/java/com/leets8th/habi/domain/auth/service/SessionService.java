package com.leets8th.habi.domain.auth.service;

import com.leets8th.habi.domain.auth.entity.LoginSession;
import com.leets8th.habi.domain.auth.repository.LoginSessionRepository;
import com.leets8th.habi.global.security.TokenGenerator;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 30일 로그인 유지, 이용할 때마다 연장 (D-585)
@Service
@RequiredArgsConstructor
public class SessionService {

    public static final Duration LIFETIME = Duration.ofDays(30);

    // 요청마다 UPDATE하지 않도록 마지막 연장에서 하루가 지났을 때만 연장
    private static final Duration EXTEND_INTERVAL = Duration.ofDays(1);

    private final LoginSessionRepository loginSessionRepository;

    public record ActiveSession(Long memberId, boolean extended) {
    }

    @Transactional
    public String create(Long memberId) {
        String token = TokenGenerator.generate();
        loginSessionRepository.save(
                new LoginSession(memberId, TokenGenerator.hash(token), OffsetDateTime.now().plus(LIFETIME)));
        return token;
    }

    @Transactional
    public Optional<ActiveSession> authenticate(String token) {
        OffsetDateTime now = OffsetDateTime.now();
        return loginSessionRepository.findValid(TokenGenerator.hash(token), now)
                .map(session -> {
                    boolean extend = session.getExpiresAt().isBefore(now.plus(LIFETIME).minus(EXTEND_INTERVAL));
                    if (extend) {
                        session.extendTo(now.plus(LIFETIME));
                    }
                    return new ActiveSession(session.getMemberId(), extend);
                });
    }

    @Transactional
    public void delete(String token) {
        loginSessionRepository.deleteByTokenHash(TokenGenerator.hash(token));
    }
}
