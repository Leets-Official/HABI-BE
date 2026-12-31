package com.leets8th.habi.domain.saju;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.leets8th.habi.global.error.ErrorStatus;
import com.leets8th.habi.global.error.GeneralException;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.CsvSource;

// 잘못된 생일·시간을 거절하는지 확인
class BirthInputValidatorTest {

    // PM 정답 데이터의 기준일
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 26);

    private final BirthInputValidator validator = new BirthInputValidator(new LunarDateConverter());

    @ParameterizedTest(name = "{0} {2} {3} 윤달 {4} {5} → {8}")
    @CsvFileSource(resources = "/saju/invalid_cases_50.csv", numLinesToSkip = 1)
    void 잘못된_입력을_거절한다(String caseId, String group, CalendarType calendarType, String date,
                      boolean leapMonth, String time, LocalDate asOf, String status, String expected) {
        // 미래 날짜는 우리 API에서 OUT_OF_RANGE로 응답
        String errorCode = expected.equals("FUTURE_DATE") ? "OUT_OF_RANGE" : expected;

        assertRejected(calendarType, date, leapMonth, time, asOf, ErrorStatus.valueOf(errorCode));
    }

    @ParameterizedTest(name = "{0} {2} {5} → {8}")
    @CsvFileSource(resources = "/saju/historical_exception_12.csv", numLinesToSkip = 1)
    void 없거나_두_번_있는_시간을_거절한다(String caseId, String previousId, String date, CalendarType calendarType,
                             boolean leapMonth, String time, LocalDate asOf, String status, ErrorStatus expected) {
        assertRejected(calendarType, date, leapMonth, time, asOf, expected);

        // 시간 모름으로 다시 요청하면 통과
        assertThat(validator.validate(calendarType, date, leapMonth, null, asOf))
                .isEqualTo(new BirthDateTime(LocalDate.parse(date), null));
    }

    // 범위의 양 끝은 통과. 음력은 양력으로 바꾼 날짜로 판단
    @ParameterizedTest(name = "{0} {1} → 양력 {2}")
    @CsvSource({
            "SOLAR, 1950-01-01, 1950-01-01",
            "SOLAR, 2026-12-26, 2026-12-26",
            "LUNAR, 1949-11-13, 1950-01-01",
            "LUNAR, 2026-11-18, 2026-12-26"
    })
    void 범위의_첫날과_마지막날은_통과한다(CalendarType calendarType, String date, LocalDate expected) {
        assertThat(validator.validate(calendarType, date, false, "12:34", TODAY))
                .isEqualTo(new BirthDateTime(expected, LocalTime.of(12, 34)));
    }

    // 정답 데이터 50건에 없는 경우
    @ParameterizedTest(name = "{0} {1} 윤달 {2} → {3}")
    @CsvSource({
            "SOLAR, 1949-12-31, false, OUT_OF_RANGE",
            "SOLAR, 2026-12-27, false, OUT_OF_RANGE",
            "LUNAR, 1949-11-12, false, OUT_OF_RANGE",
            "LUNAR, 2026-11-19, false, OUT_OF_RANGE",
            "LUNAR, 1800-01-01, false, OUT_OF_RANGE",
            "LUNAR, 2200-01-01, false, OUT_OF_RANGE",
            "LUNAR, 2023-01-30, false, INVALID_DATE",
            "LUNAR, 2023-02-30, true,  INVALID_DATE",
            "LUNAR, 2023-13-01, false, INVALID_DATE",
            "LUNAR, 2023-13-01, true,  INVALID_DATE",
            "LUNAR, 2023-1-1,   false, INVALID_DATE",
            "LUNAR, 2023-03-01, true,  INVALID_LEAP_MONTH",
            "SOLAR, 2000-1-1,   false, INVALID_DATE",
            "SOLAR, 20000101,   false, INVALID_DATE",
            "SOLAR, ,           false, INVALID_DATE",
            ",      2000-01-01, false, INVALID_INPUT",
            "SOLAR, 2000-01-01, true,  INVALID_LEAP_MONTH"
    })
    void 잘못된_날짜를_거절한다(CalendarType calendarType, String date, boolean leapMonth, ErrorStatus expected) {
        assertRejected(calendarType, date, leapMonth, "12:00", TODAY, expected);
    }

    @Test
    void 음력_윤달을_양력으로_바꾼다() {
        assertThat(validator.validate(CalendarType.LUNAR, "2023-02-27", true, "12:34", TODAY))
                .isEqualTo(new BirthDateTime(LocalDate.of(2023, 4, 17), LocalTime.of(12, 34)));
    }

    // 올바른 입력을 잘못 거절하지 않는지 확인
    @ParameterizedTest(name = "{0} 음력 {2} 윤달 {3} → 양력 {1}")
    @CsvFileSource(resources = "/saju/conversion_cases_1000.csv", numLinesToSkip = 1)
    void 올바른_음력_생일은_통과한다(String caseId, LocalDate solar, String lunar, boolean leapMonth) {
        assertThat(validator.validate(CalendarType.LUNAR, lunar, leapMonth, null, TODAY))
                .isEqualTo(new BirthDateTime(solar, null));
    }

    @ParameterizedTest
    @CsvSource({"00:00", "09:59", "19:59", "23:59"})
    void 올바른_시간은_통과한다(String time) {
        assertThat(validator.validate(CalendarType.SOLAR, "2000-06-15", false, time, TODAY).time())
                .isEqualTo(time);
    }

    // 빈 글자는 시간 모름(null)이 아니라 잘못된 시간
    @Test
    void 빈_시간을_거절한다() {
        assertRejected(CalendarType.SOLAR, "2000-06-15", false, "", TODAY, ErrorStatus.INVALID_TIME);
    }

    private void assertRejected(CalendarType calendarType, String date, boolean leapMonth,
                                String time, LocalDate today, ErrorStatus expected) {
        assertThatThrownBy(() -> validator.validate(calendarType, date, leapMonth, time, today))
                .isInstanceOfSatisfying(GeneralException.class,
                        e -> assertThat(e.getErrorStatus()).isEqualTo(expected));
    }
}
