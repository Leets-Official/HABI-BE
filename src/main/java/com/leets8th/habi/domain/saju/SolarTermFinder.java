package com.leets8th.habi.domain.saju;

import io.github.jaeyeonling.saju.astronomy.SolarLongitude;
import java.time.Instant;
import org.springframework.stereotype.Component;

// 달이 바뀌는 절기(입춘, 경칩, 청명 등)의 시작 순간을 찾음
// 절기 시각 라이브러리는 이 클래스에서만 사용
@Component
public class SolarTermFinder {

    private static final double UNIX_EPOCH_JULIAN_DAY = 2440587.5;
    private static final double SECONDS_PER_DAY = 86_400;
    private static final double NANOS_PER_DAY = 86_400_000_000_000.0;

    // 보정 1. 천문 계산용 시각(TT)에서 실제 시각(UTC)으로 바꿀 때 빼는 값
    // 라이브러리는 옛 예측값(2026년 약 75초)을 쓰므로 2017년부터는 IERS 공지 값(37초 + 32.184초)을 사용
    private static final int FIXED_OFFSET_START_YEAR = 2017;
    private static final double TT_MINUS_UTC_SECONDS = 69.184;

    // 보정 2. 지구 자전축 방향이 변하는 속도(세차)의 옛 값과 최신 값 차이. 2000년 기준 1년에 약 0.073초
    private static final double PRECESSION_SECONDS_PER_YEAR = 0.0731;

    // 양력 month월에 시작하는 절기의 순간 (1월 소한, 2월 입춘, 3월 경칩 ... 12월 대설)
    public Instant startOf(int year, int month) {
        // 라이브러리의 절기 번호: 춘분 0부터 15도마다 1씩 증가 (입춘 21)
        int termIndex = (17 + 2 * month) % 24;
        double julianDay = year >= FIXED_OFFSET_START_YEAR
                ? SolarLongitude.INSTANCE.solarTermInstantTT(year, termIndex) - TT_MINUS_UTC_SECONDS / SECONDS_PER_DAY
                : SolarLongitude.INSTANCE.solarTermInstantUT(year, termIndex);

        double yearsSince2000 = year + (month - 1) / 12.0 - 2000;
        julianDay += PRECESSION_SECONDS_PER_YEAR * yearsSince2000 / SECONDS_PER_DAY;

        return Instant.EPOCH.plusNanos((long) ((julianDay - UNIX_EPOCH_JULIAN_DAY) * NANOS_PER_DAY));
    }
}
