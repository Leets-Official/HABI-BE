package com.leets8th.habi.domain.saju;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.jaeyeonling.saju.derivation.SajuConfig;
import io.github.jaeyeonling.saju.korea.Birthplace;
import io.github.jaeyeonling.saju.korea.KoreanSaju;
import io.github.jaeyeonling.saju.korea.KoreanSajuConfig;
import io.github.jaeyeonling.saju.korea.TrueSolarTimePolicy;
import io.github.jaeyeonling.saju.lunar.CalendarBasis;
import io.github.jaeyeonling.saju.lunar.LunarConverter;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

// 만세력 라이브러리가 잘 들어왔는지, 우리가 쓸 설정으로 동작하는지 확인
class SajuLibraryTest {

    @Test
    void 연주와_월주를_받아온다() {
        // 진태양시 보정 끄기 (기획 규칙)
        var config = new KoreanSajuConfig(new SajuConfig(), TrueSolarTimePolicy.NONE);
        var chart = KoreanSaju.fromCivilTime(2000, 1, 1, 22, 59, Birthplace.SEOUL.getLongitudeDeg(), config);

        assertThat(chart.getYear().getGanji().getKoreanName()).isEqualTo("기묘");
        assertThat(chart.getMonth().getGanji().getKoreanName()).isEqualTo("병자");
    }

    @Test
    void 음력을_양력으로_바꾼다() {
        var solar = LunarConverter.toSolar(2009, 2, 30, false, CalendarBasis.KOREA);

        assertThat(LocalDate.of(solar.year, solar.month, solar.day)).isEqualTo("2009-03-26");
    }
}
