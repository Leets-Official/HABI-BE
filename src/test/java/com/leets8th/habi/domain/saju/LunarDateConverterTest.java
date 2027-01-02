package com.leets8th.habi.domain.saju;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

// PM 정답 데이터 1,000건으로 음력 ↔ 양력 변환을 양방향 채점
class LunarDateConverterTest {

    private final LunarDateConverter converter = new LunarDateConverter();

    @ParameterizedTest(name = "{0} 양력 {1} → 음력 {2} 윤달 {3}")
    @CsvFileSource(resources = "/saju/conversion_cases_1000.csv", numLinesToSkip = 1)
    void 양력을_음력으로_바꾼다(String caseId, LocalDate solar, String lunar, boolean leap) {
        assertThat(converter.toLunar(solar)).isEqualTo(parse(lunar, leap));
    }

    @ParameterizedTest(name = "{0} 음력 {2} 윤달 {3} → 양력 {1}")
    @CsvFileSource(resources = "/saju/conversion_cases_1000.csv", numLinesToSkip = 1)
    void 음력을_양력으로_바꾼다(String caseId, LocalDate solar, String lunar, boolean leap) {
        assertThat(converter.toSolar(parse(lunar, leap))).isEqualTo(solar);
    }

    // "2009-02-30" → LunarDate
    private LunarDate parse(String lunar, boolean leap) {
        String[] parts = lunar.split("-");
        return new LunarDate(
                Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), leap);
    }
}
