package com.leets8th.habi.domain.saju;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.CsvSource;

// 일주·시주를 PM 정답 데이터와 비교
class DayHourPillarCalculatorTest {

    private final DayHourPillarCalculator calculator = new DayHourPillarCalculator();

    // 정답 데이터는 날짜 대신 첫날의 일간 번호를 줌. 2000-01-01의 일간은 무(4)
    private static final LocalDate STEM_4_DATE = LocalDate.of(2000, 1, 1);

    @ParameterizedTest(name = "{0} 첫날 일간 {1}, {2}, {3}일 뒤")
    @CsvFileSource(resources = "/saju/hour_cases_90.csv", numLinesToSkip = 1)
    void 시주를_계산한다(String caseId, int firstDayStem, LocalTime time, int dayOffset,
                  int expectedDayStem, int expectedHourStem, int expectedHourBranch) {
        LocalDate date = STEM_4_DATE.plusDays(firstDayStem - 4 + dayOffset);

        assertThat(calculator.dayPillar(date).stem()).isEqualTo(expectedDayStem);
        assertThat(calculator.hourPillar(date, time))
                .isEqualTo(new SajuPillar(expectedHourStem,expectedHourBranch));
    }

    @ParameterizedTest(name = "{0} {1} → {4}")
    @CsvFileSource(resources = "/saju/conversion_cases_1000.csv", numLinesToSkip = 1)
    void 일주를_계산한다(String caseId, LocalDate solar, String lunar, boolean leap, String expected) {
        assertThat(calculator.dayPillar(solar).koreanName()).isEqualTo(expected);
    }

    // 사주 엔진 명세 3.3의 예시
    @ParameterizedTest(name = "{0} {1} → {2}일 {3}시")
    @CsvSource({
            "2000-01-01, 23:00, 무오, 갑자",
            "2000-01-01, 23:30, 무오, 갑자",
            "2000-01-01, 23:59, 무오, 갑자",
            "2000-01-02, 00:00, 기미, 갑자",
            "2000-01-02, 00:59, 기미, 갑자"
    })
    void 밤_11시대는_일주를_유지하고_시주_천간만_다음_날로_계산한다(
            LocalDate date, LocalTime time, String day, String hour) {
        assertThat(calculator.dayPillar(date).koreanName()).isEqualTo(day);
        assertThat(calculator.hourPillar(date, time).koreanName()).isEqualTo(hour);
    }

    // 90건은 22:59~01:00만 있어서, 나머지 시간대의 시작과 끝을 확인
    // 무일의 시주는 임자시부터 시작 (전통 시주표)
    @ParameterizedTest(name = "무오일 {0}~{1} → {2}시")
    @CsvSource({
            "00:00, 00:59, 임자",
            "01:00, 02:59, 계축",
            "03:00, 04:59, 갑인",
            "05:00, 06:59, 을묘",
            "07:00, 08:59, 병진",
            "09:00, 10:59, 정사",
            "11:00, 12:59, 무오",
            "13:00, 14:59, 기미",
            "15:00, 16:59, 경신",
            "17:00, 18:59, 신유",
            "19:00, 20:59, 임술",
            "21:00, 22:59, 계해"
    })
    void 시주는_2시간마다_바뀐다(LocalTime start, LocalTime end, String hour) {
        assertThat(calculator.hourPillar(STEM_4_DATE, start).koreanName()).isEqualTo(hour);
        assertThat(calculator.hourPillar(STEM_4_DATE, end).koreanName()).isEqualTo(hour);
    }
}
