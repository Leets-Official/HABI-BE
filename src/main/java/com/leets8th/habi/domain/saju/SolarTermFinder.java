package com.leets8th.habi.domain.saju;

import io.github.jaeyeonling.saju.astronomy.SolarLongitude;
import java.time.Instant;
import org.springframework.stereotype.Component;

// 달이 바뀌는 절기(입춘, 경칩, 청명 등)의 시작 순간을 찾음
// 절기 시각 라이브러리는 이 클래스에서만 사용
@Component
public class SolarTermFinder {

    private static final double UNIX_EPOCH_JULIAN_DAY = 2440587.5;
    private static final double NANOS_PER_DAY = 86_400_000_000_000.0;

    // 양력 month월에 시작하는 절기의 순간 (1월 소한, 2월 입춘, 3월 경칩 ... 12월 대설)
    public Instant startOf(int year, int month) {
        // 라이브러리의 절기 번호: 춘분 0부터 15도마다 1씩 증가 (입춘 21)
        int termIndex = (17 + 2 * month) % 24;
        double julianDay = SolarLongitude.INSTANCE.solarTermInstantUT(year, termIndex);
        return Instant.EPOCH.plusNanos((long) ((julianDay - UNIX_EPOCH_JULIAN_DAY) * NANOS_PER_DAY));
    }
}
