package com.leets8th.habi.domain.calc.dto.response;

import com.leets8th.habi.domain.calc.enums.Element;
import java.util.List;

// 미래 결산 결과. 화면에 보여 줄 값만 담고 사주 기둥은 넣지 않음
public record F01Response(
        String engineVersion,
        String themeKey,
        Character character,
        Phrase phrase,
        Relationship relationship,
        Rival rival,
        Opportunity opportunity,
        Summary summary
) {

    // 생일이 로그에 남지 않게 함. 별명과 배지를 함께 보면 생일을 좁힐 수 있음
    @Override
    public String toString() {
        return "F01Response[hidden]";
    }

    public record Character(String animal, String alias, String trait, String yearTheme) {
    }

    public record Phrase(String quote, String comment) {
    }

    public record Relationship(String keyword, String scene) {
    }

    public record Rival(Element element, String title, String body) {
    }

    public record Opportunity(String title, String focusPeriod, String focusSeason) {
    }

    public record Summary(List<String> keywords, List<Badge> badges) {
    }

    public record Badge(String name, String description) {
    }
}
