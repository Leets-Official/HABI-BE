package com.leets8th.habi.domain.saju;

import io.github.jaeyeonling.saju.lunar.CalendarBasis;
import io.github.jaeyeonling.saju.lunar.LunarConverter;
import java.time.LocalDate;
import org.springframework.stereotype.Component;

// 음력 ↔ 양력 변환 (한국 음력 기준)
// 음력 라이브러리는 이 클래스에서만 사용. 라이브러리를 바꾸면 이 파일만 수정
@Component
public class LunarDateConverter {

    public LocalDate toSolar(LunarDate lunar) {
        var solar = LunarConverter.toSolar(
                lunar.year(), lunar.month(), lunar.day(), lunar.leapMonth(), CalendarBasis.KOREA);
        return LocalDate.of(solar.year, solar.month, solar.day);
    }

    public LunarDate toLunar(LocalDate solar) {
        var lunar = LunarConverter.toLunar(
                solar.getYear(), solar.getMonthValue(), solar.getDayOfMonth(), CalendarBasis.KOREA);
        return new LunarDate(lunar.year, lunar.month, lunar.day, lunar.isLeapMonth);
    }
}
