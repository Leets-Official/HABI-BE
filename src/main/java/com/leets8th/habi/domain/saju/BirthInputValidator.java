package com.leets8th.habi.domain.saju;

import com.leets8th.habi.global.error.ErrorStatus;
import com.leets8th.habi.global.error.GeneralException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// 생일·시간 입력 검사. 잘못된 값은 고치지 않고 거절
@Component
@RequiredArgsConstructor
public class BirthInputValidator {

    private static final LocalDate MIN_DATE = LocalDate.of(1950, 1, 1);
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final LunarDateConverter lunarDateConverter;

    // date: yyyy-MM-dd, time: HH:mm (모르면 null), today: 한국 기준 오늘
    public BirthDateTime validate(CalendarType calendarType, String date, boolean leapMonth,
                                  String time, LocalDate today) {
        // 비어 있는데 양력으로 계산하면 틀린 사주가 나오므로 거절
        if (calendarType == null) {
            throw new GeneralException(ErrorStatus.INVALID_INPUT);
        }
        if (calendarType == CalendarType.SOLAR && leapMonth) {
            throw new GeneralException(ErrorStatus.INVALID_LEAP_MONTH);
        }

        LocalDate solarDate = calendarType == CalendarType.LUNAR
                ? parseLunarDate(date, leapMonth, today)
                : parseSolarDate(date);
        // 범위는 양력으로 바꾼 뒤에 검사
        checkRange(solarDate, today);

        LocalTime birthTime = parseTime(time);
        if (birthTime != null) {
            checkTimeExistsOnce(solarDate, birthTime);
        }
        return new BirthDateTime(solarDate, birthTime);
    }

    private LocalDate parseSolarDate(String date) {
        checkDateFormat(date);
        try {
            return LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            throw new GeneralException(ErrorStatus.INVALID_DATE);
        }
    }

    private LocalDate parseLunarDate(String date, boolean leapMonth, LocalDate today) {
        checkDateFormat(date);
        String[] parts = date.split("-");
        int year = Integer.parseInt(parts[0]);
        int month = Integer.parseInt(parts[1]);
        int day = Integer.parseInt(parts[2]);

        // 양력 1950-01-01은 음력 1949년. 그보다 이른 해와 미래의 해는 변환할 필요 없이 범위 밖
        if (year < MIN_DATE.getYear() - 1 || year > today.getYear()) {
            throw new GeneralException(ErrorStatus.OUT_OF_RANGE);
        }
        if (month < 1 || month > 12) {
            throw new GeneralException(ErrorStatus.INVALID_DATE);
        }
        // 윤달이 있는지는 그 달 1일로 확인
        if (leapMonth) {
            toSolar(new LunarDate(year, month, 1, true), ErrorStatus.INVALID_LEAP_MONTH);
        }
        return toSolar(new LunarDate(year, month, day, leapMonth), ErrorStatus.INVALID_DATE);
    }

    // 라이브러리는 없는 음력 날짜를 받으면 IllegalArgumentException을 던짐
    private LocalDate toSolar(LunarDate lunarDate, ErrorStatus errorStatus) {
        try {
            return lunarDateConverter.toSolar(lunarDate);
        } catch (IllegalArgumentException e) {
            throw new GeneralException(errorStatus);
        }
    }

    private void checkDateFormat(String date) {
        if (date == null || !date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
            throw new GeneralException(ErrorStatus.INVALID_DATE);
        }
    }

    // 1950-01-01보다 이르거나 오늘보다 늦으면 거절
    private void checkRange(LocalDate solarDate, LocalDate today) {
        if (solarDate.isBefore(MIN_DATE) || solarDate.isAfter(today)) {
            throw new GeneralException(ErrorStatus.OUT_OF_RANGE);
        }
    }

    // 00:00 ~ 23:59만 허용
    private LocalTime parseTime(String time) {
        if (time == null) {
            return null;
        }
        if (!time.matches("([01][0-9]|2[0-3]):[0-5][0-9]")) {
            throw new GeneralException(ErrorStatus.INVALID_TIME);
        }
        return LocalTime.parse(time);
    }

    // 서머타임·표준시 변경으로 없는 시간(0개)이나 두 번 있는 시간(2개)은 거절
    private void checkTimeExistsOnce(LocalDate solarDate, LocalTime time) {
        int count = SEOUL.getRules().getValidOffsets(solarDate.atTime(time)).size();
        if (count == 0) {
            throw new GeneralException(ErrorStatus.BIRTH_TIME_GAP);
        }
        if (count == 2) {
            throw new GeneralException(ErrorStatus.BIRTH_TIME_OVERLAP);
        }
    }
}
