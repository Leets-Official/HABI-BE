package com.leets8th.habi.domain.auth.enums;

import java.time.Duration;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum DraftKind {

    LOGIN(Duration.ofMinutes(15)),   // 로그인 전에 하던 일
    SIGNUP(Duration.ofMinutes(30)),  // 카카오 인증은 끝났지만 약관에 동의하기 전
    HANDOFF(Duration.ofMinutes(5));  // 외부 브라우저 이동

    private final Duration lifetime;
}
