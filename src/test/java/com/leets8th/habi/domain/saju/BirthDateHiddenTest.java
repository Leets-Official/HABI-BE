package com.leets8th.habi.domain.saju;

import static org.assertj.core.api.Assertions.assertThat;

import com.leets8th.habi.domain.calc.dto.request.F01Request;
import com.leets8th.habi.domain.calc.dto.response.F01Response;
import com.leets8th.habi.domain.calc.enums.Element;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;

// 생일이 들어 있는 객체를 로그에 찍어도 생일과 태어난 시간이 나오지 않는지 확인
// 클래스 이름만 나오는지 비교하므로 다른 값이 하나라도 섞이면 실패
class BirthDateHiddenTest {

    private static final LocalDate DATE = LocalDate.of(1987, 6, 5);
    private static final LocalTime TIME = LocalTime.of(4, 32);

    @Test
    void BirthDateTime은_생일과_시간을_숨긴다() {
        assertThat(new BirthDateTime(DATE, TIME)).hasToString("BirthDateTime[hidden]");
    }

    @Test
    void LunarDate는_음력_생일을_숨긴다() {
        assertThat(new LunarDate(1987, 5, 10, false)).hasToString("LunarDate[hidden]");
    }

    @Test
    void SajuResult는_생일과_사주를_숨긴다() {
        SajuPillar pillar = SajuPillar.fromIndex(14);
        SajuChart chart = new SajuChart(pillar, pillar, pillar, pillar);

        assertThat(new SajuResult(DATE, chart, chart)).hasToString("SajuResult[hidden]");
    }

    @Test
    void SajuChart는_네_기둥을_숨긴다() {
        SajuPillar pillar = SajuPillar.fromIndex(14);

        assertThat(new SajuChart(pillar, pillar, pillar, pillar)).hasToString("SajuChart[hidden]");
    }

    @Test
    void F01Request는_생일과_시간을_숨긴다() {
        assertThat(new F01Request("1987-06-05", CalendarType.SOLAR, false, "04:32", "INTJ"))
                .hasToString("F01Request[hidden]");
    }

    @Test
    void F01Response는_별명과_배지를_숨긴다() {
        F01Response response = new F01Response("버전", "테마",
                new F01Response.Character("동물", "별명", "성향", "연간 테마"),
                new F01Response.Phrase("인용문", "해설"),
                new F01Response.Relationship("키워드", "장면"),
                new F01Response.Rival(Element.WOOD, "제목", "본문"),
                new F01Response.Opportunity("제목", "시기", "시기 표현"),
                new F01Response.Summary(List.of("키워드"), List.of(new F01Response.Badge("배지", "설명"))));

        assertThat(response).hasToString("F01Response[hidden]");
    }
}
