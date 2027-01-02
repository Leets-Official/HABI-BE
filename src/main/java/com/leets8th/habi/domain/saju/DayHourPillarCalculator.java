package com.leets8th.habi.domain.saju;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Component;

// 일주·시주 계산 (사주 엔진 명세 3.3)
// 23시대 규칙이 라이브러리와 달라서 직접 계산. 입력한 시계 시각을 그대로 사용
@Component
public class DayHourPillarCalculator {

    // 기준일: 2000-01-01 = 무오 (60갑자 54번)
    private static final LocalDate BASE_DATE = LocalDate.of(2000, 1, 1);
    private static final int BASE_INDEX = 54;

    // 일주: 기준일부터 지난 날 수만큼 이동. 자정에만 바뀜
    public SajuPillar dayPillar(LocalDate solarDate) {
        long days = ChronoUnit.DAYS.between(BASE_DATE, solarDate);
        // 기준일 이전 날짜는 음수라서 % 대신 floorMod 사용
        return SajuPillar.fromIndex(Math.floorMod(BASE_INDEX + days, 60));
    }

    // 시주: 23시부터 자시, 이후 2시간 간격
    public SajuPillar hourPillar(LocalDate solarDate, LocalTime time) {
        int minuteOfDay = time.getHour() * 60 + time.getMinute();
        int branch = (minuteOfDay + 60) / 120 % 12;

        // 23시대는 일주는 그대로 두고, 시주의 천간만 다음 날 일간으로 계산
        int dayStem = dayPillar(solarDate).stem();
        int seed = time.getHour() == 23 ? dayStem + 1 : dayStem;
        int stem = (2 * seed + branch) % 10;

        return new SajuPillar(stem, branch);
    }
}
