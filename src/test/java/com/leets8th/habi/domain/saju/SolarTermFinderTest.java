package com.leets8th.habi.domain.saju;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

// 절기 시각을 한국천문연구원 공개 시각과 비교
class SolarTermFinderTest {

    private final SolarTermFinder solarTermFinder = new SolarTermFinder();

    // 공개 시각은 분까지만 있어서 초를 반올림해 비교 (2021~2027년, 84건)
    @ParameterizedTest(name = "{0}년 {1} → {2}")
    @CsvFileSource(resources = "/saju/kasi_terms_84.csv", numLinesToSkip = 1)
    void 절기_시각이_천문연구원_공개_시각과_같다(int year, String term, OffsetDateTime published) {
        Instant start = solarTermFinder.startOf(year, published.getMonthValue());

        assertThat(start.plusSeconds(30).truncatedTo(ChronoUnit.MINUTES)).isEqualTo(published.toInstant());
    }
}
