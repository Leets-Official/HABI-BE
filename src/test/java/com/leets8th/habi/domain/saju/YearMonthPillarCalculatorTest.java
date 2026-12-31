package com.leets8th.habi.domain.saju;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.CsvSource;

// 연주·월주를 PM 정답 데이터와 비교
class YearMonthPillarCalculatorTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final YearMonthPillarCalculator calculator =
            new YearMonthPillarCalculator(new SolarTermFinder());

    // 입춘 순간을 정답 데이터의 값으로 고정하고, 직전·정각·직후를 확인
    @ParameterizedTest(name = "{0} 출생 {3}, 입춘 {4} → {5}")
    @CsvFileSource(resources = "/saju/term_rule_9.csv", numLinesToSkip = 1)
    void 절기가_시작하는_순간부터_새_달이다(String caseId, LocalDate date, LocalTime time,
                             OffsetDateTime birth, OffsetDateTime termStart, String expected) {
        var fixedTerm = new SolarTermFinder() {
            @Override
            public Instant startOf(int year, int month) {
                return termStart.toInstant();
            }
        };
        var fixedCalculator = new YearMonthPillarCalculator(fixedTerm);
        boolean before = expected.equals("BEFORE");

        assertThat(fixedCalculator.yearPillar(birth.toInstant()).koreanName()).isEqualTo(before ? "임인" : "계묘");
        assertThat(fixedCalculator.monthPillar(birth.toInstant()).koreanName()).isEqualTo(before ? "계축" : "갑인");
    }

    // PM 정답 1,300건 중 절기마다 3분 전과 3분 후
    @ParameterizedTest(name = "{0} {5}: {1} {2} → {3}년 {4}월")
    @CsvSource({
            "CAL-0652, 1990-02-04, 11:11, 기사, 정축, 입춘 전",
            "CAL-0653, 1990-02-04, 11:17, 경오, 무인, 입춘 후",
            "CAL-0752, 2023-01-06, 00:02, 임인, 임자, 소한 전",
            "CAL-0753, 2023-01-06, 00:08, 임인, 계축, 소한 후",
            "CAL-0756, 2023-03-06, 05:33, 계묘, 갑인, 경칩 전",
            "CAL-0757, 2023-03-06, 05:39, 계묘, 을묘, 경칩 후",
            "CAL-0760, 2023-04-05, 10:10, 계묘, 을묘, 청명 전",
            "CAL-0761, 2023-04-05, 10:16, 계묘, 병진, 청명 후",
            "CAL-0764, 2023-05-06, 03:16, 계묘, 병진, 입하 전",
            "CAL-0765, 2023-05-06, 03:22, 계묘, 정사, 입하 후",
            "CAL-0768, 2023-06-06, 07:15, 계묘, 정사, 망종 전",
            "CAL-0769, 2023-06-06, 07:21, 계묘, 무오, 망종 후",
            "CAL-0772, 2023-07-07, 17:28, 계묘, 무오, 소서 전",
            "CAL-0773, 2023-07-07, 17:34, 계묘, 기미, 소서 후",
            "CAL-0776, 2023-08-08, 03:20, 계묘, 기미, 입추 전",
            "CAL-0777, 2023-08-08, 03:26, 계묘, 경신, 입추 후",
            "CAL-0780, 2023-09-08, 06:24, 계묘, 경신, 백로 전",
            "CAL-0781, 2023-09-08, 06:30, 계묘, 신유, 백로 후",
            "CAL-0784, 2023-10-08, 22:13, 계묘, 신유, 한로 전",
            "CAL-0785, 2023-10-08, 22:19, 계묘, 임술, 한로 후",
            "CAL-0788, 2023-11-08, 01:33, 계묘, 임술, 입동 전",
            "CAL-0789, 2023-11-08, 01:39, 계묘, 계해, 입동 후",
            "CAL-0792, 2023-12-07, 18:30, 계묘, 계해, 대설 전",
            "CAL-0793, 2023-12-07, 18:36, 계묘, 갑자, 대설 후",
            "CAL-1232, 1987-07-08, 01:33, 정묘, 병오, 서머타임 소서 전",
            "CAL-1233, 1987-07-08, 01:43, 정묘, 정미, 서머타임 소서 후",
            "CAL-1236, 1988-08-07, 17:15, 무진, 기미, 서머타임 입추 전",
            "CAL-1237, 1988-08-07, 17:25, 무진, 경신, 서머타임 입추 후"
    })
    void 절기_전후의_연주와_월주를_계산한다(String caseId, LocalDate date, LocalTime time,
                             String year, String month, String note) {
        Instant birth = date.atTime(time).atZone(SEOUL).toInstant();

        assertThat(calculator.yearPillar(birth).koreanName()).isEqualTo(year);
        assertThat(calculator.monthPillar(birth).koreanName()).isEqualTo(month);
    }
}
