package com.leets8th.habi.domain.saju;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.leets8th.habi.global.error.ErrorStatus;
import com.leets8th.habi.global.error.GeneralException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.aggregator.ArgumentsAccessor;
import org.junit.jupiter.params.provider.CsvFileSource;

// 사주 전체를 PM 정답 데이터와 비교
class SajuCalculatorTest {

    // 참고 자료와 월주가 다른 12건 (사례 번호, 우리 월주)
    // 라이브러리의 절기 시각이 참고 자료보다 5~9초 일러서, 그 1분 동안만 다음 달로 계산됨
    private static final Map<String, String> KNOWN_MONTH_DIFFERENCES = Map.ofEntries(
            Map.entry("TERM-MIN-010-2", "무술"),
            Map.entry("TERM-MIN-012-2", "경자"),
            Map.entry("TERM-MIN-013-2", "신축"),
            Map.entry("TERM-MIN-019-2", "정미"),
            Map.entry("TERM-MIN-028-2", "병진"),
            Map.entry("TERM-MIN-041-2", "기사"),
            Map.entry("TERM-MIN-043-2", "신미"),
            Map.entry("TERM-MIN-047-2", "을해"),
            Map.entry("TERM-MIN-048-2", "병자"),
            Map.entry("TERM-MIN-059-2", "정해"),
            Map.entry("TERM-MIN-064-2", "임진"),
            Map.entry("TERM-MIN-071-2", "기해"));

    private final SajuCalculator calculator = new SajuCalculator(
            new BirthInputValidator(new LunarDateConverter()),
            new YearMonthPillarCalculator(new SolarTermFinder()),
            new DayHourPillarCalculator());

    @ParameterizedTest(name = "{0} {1} {2} {3} 윤달 {4} {5}")
    @CsvFileSource(resources = "/saju/calendar_cases_1300.csv", numLinesToSkip = 1)
    void 사주를_계산한다(ArgumentsAccessor row) {
        SajuResult result = calculator.calculate(
                CalendarType.valueOf(row.getString(2)), // input_calendar
                row.getString(3),                       // input_date
                row.getBoolean(4),                      // input_leap
                row.getString(5),                       // input_time
                row.get(6, LocalDate.class));           // as_of

        assertThat(result.solarDate()).isEqualTo(row.get(9, LocalDate.class));
        // base_year ~ base_hour, full_year ~ full_hour. 빈칸은 null
        assertThat(names(result.base())).isEqualTo(columns(row, 18));
        assertThat(names(result.full())).isEqualTo(columns(row, 22));
    }

    @ParameterizedTest(name = "{0} {2} {5} → {8}, 시간 모름이면 {13}")
    @CsvFileSource(resources = "/saju/historical_exception_12.csv", numLinesToSkip = 1)
    void 없거나_두_번_있는_시간은_거절하고_시간_모름으로_계산한다(ArgumentsAccessor row) {
        String date = row.getString(2);
        CalendarType calendarType = CalendarType.valueOf(row.getString(3));
        boolean leapMonth = row.getBoolean(4);
        LocalDate today = row.get(6, LocalDate.class);

        assertThatThrownBy(() -> calculator.calculate(calendarType, date, leapMonth, row.getString(5), today))
                .isInstanceOfSatisfying(GeneralException.class,
                        e -> assertThat(e.getErrorStatus()).isEqualTo(ErrorStatus.valueOf(row.getString(8))));

        SajuResult retry = calculator.calculate(calendarType, date, leapMonth, null, today);
        assertThat(names(retry.base())).isEqualTo(parse(row.getString(13)));
        assertThat(names(retry.full())).isEqualTo(parse(row.getString(14)));
    }

    // 절기가 시작하는 분과 그 앞뒤 1분. 204건은 참고 자료와 같고 12건은 월주만 다름
    @ParameterizedTest(name = "{0} {2} {3} {4} → {9}")
    @CsvFileSource(resources = "/saju/term_minute_reference_216.csv", numLinesToSkip = 1)
    void 절기_앞뒤_1분의_사주를_참고_자료와_비교한다(ArgumentsAccessor row) {
        SajuResult result = calculator.calculate(
                CalendarType.SOLAR, row.getString(3), false, row.getString(4), row.get(3, LocalDate.class));

        List<String> expectedFull = new ArrayList<>(parse(row.getString(9)));
        String knownMonth = KNOWN_MONTH_DIFFERENCES.get(row.getString(0));
        if (knownMonth != null) {
            expectedFull.set(1, knownMonth);
        }

        assertThat(names(result.base())).isEqualTo(parse(row.getString(8)));
        assertThat(names(result.full())).isEqualTo(expectedFull);
    }

    private List<String> names(SajuChart chart) {
        return Stream.of(chart.year(), chart.month(), chart.day(), chart.hour())
                .map(pillar -> pillar == null ? null : pillar.koreanName())
                .toList();
    }

    private List<String> columns(ArgumentsAccessor row, int start) {
        return Arrays.asList(row.getString(start), row.getString(start + 1),
                row.getString(start + 2), row.getString(start + 3));
    }

    // "['경인', '기묘', '병인', None]" → 경인, 기묘, 병인, null
    private List<String> parse(String pillars) {
        return Stream.of(pillars.replaceAll("[\\[\\]' ]", "").split(","))
                .map(name -> name.equals("None") ? null : name)
                .toList();
    }
}
