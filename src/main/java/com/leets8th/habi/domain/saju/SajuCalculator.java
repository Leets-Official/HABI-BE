package com.leets8th.habi.domain.saju;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// 생일로 사주를 계산. 다른 도메인에서는 이 클래스만 사용
@Component
@RequiredArgsConstructor
public class SajuCalculator {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final BirthInputValidator birthInputValidator;
    private final YearMonthPillarCalculator yearMonthPillarCalculator;
    private final DayHourPillarCalculator dayHourPillarCalculator;

    // date: yyyy-MM-dd, time: HH:mm (모르면 null), today: 한국 기준 오늘
    public SajuResult calculate(CalendarType calendarType, String date, boolean leapMonth,
                                String time, LocalDate today) {
        BirthDateTime birth = birthInputValidator.validate(calendarType, date, leapMonth, time, today);

        SajuChart base = baseChart(birth.solarDate());
        SajuChart full = birth.time() == null ? base : fullChart(birth.solarDate(), birth.time());
        return new SajuResult(birth.solarDate(), base, full);
    }

    // 그날의 첫 순간과 마지막 순간의 기둥이 다르면 확정할 수 없으므로 제외
    private SajuChart baseChart(LocalDate date) {
        Instant first = date.atStartOfDay(SEOUL).toInstant();
        // 23시대가 두 번 있는 날은 나중 것이 마지막
        Instant last = date.atTime(23, 59).atZone(SEOUL).withLaterOffsetAtOverlap().toInstant();

        return new SajuChart(
                sameOrNull(yearMonthPillarCalculator.yearPillar(first), yearMonthPillarCalculator.yearPillar(last)),
                sameOrNull(yearMonthPillarCalculator.monthPillar(first), yearMonthPillarCalculator.monthPillar(last)),
                dayHourPillarCalculator.dayPillar(date),
                null);
    }

    // 연주·월주는 실제 순간으로, 일주·시주는 입력한 시계 시각으로 계산
    private SajuChart fullChart(LocalDate date, LocalTime time) {
        Instant birth = date.atTime(time).atZone(SEOUL).toInstant();

        return new SajuChart(
                yearMonthPillarCalculator.yearPillar(birth),
                yearMonthPillarCalculator.monthPillar(birth),
                dayHourPillarCalculator.dayPillar(date),
                dayHourPillarCalculator.hourPillar(date, time));
    }

    private SajuPillar sameOrNull(SajuPillar first, SajuPillar last) {
        return first.equals(last) ? first : null;
    }
}
