package com.leets8th.habi.domain.saju;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// 연주·월주 계산 (사주 엔진 명세 3.2, 3.5)
// 연주는 입춘, 월주는 절기가 시작하는 순간에 바뀜. 정확히 그 순간부터 새 달
@Component
@RequiredArgsConstructor
public class YearMonthPillarCalculator {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final SolarTermFinder solarTermFinder;

    // 연주: 입춘(2월 절기) 전이면 지난해. 서기 4년 = 갑자
    public SajuPillar yearPillar(Instant birth) {
        int year = Math.floorDiv(termMonthNumber(birth) - 1, 12);
        return SajuPillar.fromIndex(Math.floorMod(year - 4, 60));
    }

    // 월주: 절기가 바뀔 때마다 60갑자가 1씩 증가
    public SajuPillar monthPillar(Instant birth) {
        // 1999년 12월 절기(대설)부터 병자월 (60갑자 12번)
        return SajuPillar.fromIndex(Math.floorMod(termMonthNumber(birth) + 13, 60));
    }

    // 태어난 순간에 적용되는 절기를 연속된 번호로 표시. 입춘이 그해의 1번째
    private int termMonthNumber(Instant birth) {
        ZonedDateTime seoulTime = birth.atZone(SEOUL);
        int year = seoulTime.getYear();
        int month = seoulTime.getMonthValue();
        boolean started = !birth.isBefore(solarTermFinder.startOf(year, month));

        int number = year * 12 + month - 1;
        return started ? number : number - 1;
    }
}
