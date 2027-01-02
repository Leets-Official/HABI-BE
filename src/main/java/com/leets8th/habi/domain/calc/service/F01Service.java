package com.leets8th.habi.domain.calc.service;

import com.leets8th.habi.domain.calc.dto.request.F01Request;
import com.leets8th.habi.domain.calc.dto.response.F01Response;
import com.leets8th.habi.domain.saju.SajuCalculator;
import com.leets8th.habi.domain.saju.SajuChart;
import com.leets8th.habi.domain.saju.SajuResult;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

// 미래 결산 결과를 만듦. 입력과 결과는 저장하지 않고 로그에도 남기지 않음
@Service
@RequiredArgsConstructor
public class F01Service {

    // 어떤 계산 규칙으로 나온 결과인지 나타내는 버전. 원고 버전과는 별개
    private static final String ENGINE_VERSION = "SAJU-1.0.0";
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final SajuCalculator sajuCalculator;
    private final F01CopyReader copyReader;
    private final BadgeCalculator badgeCalculator;

    public F01Response calculate(F01Request request) {
        SajuResult result = sajuCalculator.calculate(request.calendarType(), request.birthDate(),
                request.leapMonth(), request.birthTime(), LocalDate.now(SEOUL));

        // 시간을 입력해도 결과가 바뀌지 않도록 base만 사용
        SajuChart base = result.base();
        F01Response copy = copyReader.find(base.day().koreanName());
        List<F01Response.Badge> badges = copyReader.findBadges(badgeCalculator.calculate(base));

        // 엔진 버전과 배지만 서버가 채우고 나머지는 원고 그대로
        return new F01Response(
                ENGINE_VERSION,
                copy.themeKey(),
                copy.character(),
                copy.phrase(),
                copy.relationship(),
                copy.rival(),
                copy.opportunity(),
                new F01Response.Summary(copy.summary().keywords(), badges));
    }
}
