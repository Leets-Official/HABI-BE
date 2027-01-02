package com.leets8th.habi.domain.calc.enums;

import com.leets8th.habi.domain.saju.SajuPillar;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

// 일간(태어난 날의 천간). 캐릭터와 2027년 테마를 정함
// 만세력의 천간 번호(갑=0)로 찾으므로 순서를 바꾸면 안 됨
@Getter
@RequiredArgsConstructor
public enum DayMaster {

    GAP(Element.WOOD, "DEER", "SANG_GWAN"),       // 갑목 사슴, 상관
    EUL(Element.WOOD, "RABBIT", "SIK_SIN"),       // 을목 토끼, 식신
    BYEONG(Element.FIRE, "LION", "GEOP_JAE"),     // 병화 사자, 겁재
    JEONG(Element.FIRE, "FOX", "BI_GYEON"),       // 정화 여우, 비견
    MU(Element.EARTH, "BEAR", "JEONG_IN"),        // 무토 곰, 정인
    GI(Element.EARTH, "CAPYBARA", "PYEON_IN"),    // 기토 카피바라, 편인
    GYEONG(Element.METAL, "WOLF", "JEONG_GWAN"),  // 경금 늑대, 정관
    SIN(Element.METAL, "CAT", "PYEON_GWAN"),      // 신금 고양이, 편관
    IM(Element.WATER, "DOLPHIN", "JEONG_JAE"),    // 임수 돌고래, 정재
    GYE(Element.WATER, "OTTER", "PYEON_JAE");     // 계수 수달, 편재

    private final Element element;
    private final String animal;
    private final String themeKey; // 테마 문장은 원고에서 찾음

    public static DayMaster from(SajuPillar dayPillar) {
        return values()[dayPillar.stem()];
    }
}
