package com.leets8th.habi.domain.calc.enums;

import com.leets8th.habi.domain.saju.SajuPillar;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

// 일간(태어난 날의 천간). 캐릭터와 2027년 테마를 정함
// 만세력의 천간 번호(갑=0)로 찾으므로 순서를 바꾸면 안 됨
@Getter
@RequiredArgsConstructor
public enum DayMaster {

    GAP("갑", Element.WOOD, "DEER", "사슴", "SANG_GWAN"), // 상관
    EUL("을", Element.WOOD, "RABBIT", "토끼", "SIK_SIN"), // 식신
    BYEONG("병", Element.FIRE, "LION", "사자", "GEOP_JAE"), // 겁재
    JEONG("정", Element.FIRE, "FOX", "여우", "BI_GYEON"), // 비견
    MU("무", Element.EARTH, "BEAR", "곰", "JEONG_IN"), // 정인
    GI("기", Element.EARTH, "CAPYBARA", "카피바라", "PYEON_IN"), // 편인
    GYEONG("경", Element.METAL, "WOLF", "늑대", "JEONG_GWAN"), // 정관
    SIN("신", Element.METAL, "CAT", "고양이", "PYEON_GWAN"), // 편관
    IM("임", Element.WATER, "DOLPHIN", "돌고래", "JEONG_JAE"), // 정재
    GYE("계", Element.WATER, "OTTER", "수달", "PYEON_JAE"); // 편재

    private final String koreanName;
    private final Element element;
    private final String animal;
    private final String animalName; // 별명 뒤에 붙는 한글 이름
    private final String themeKey; // 테마 문장은 원고에서 찾음

    public static DayMaster from(SajuPillar dayPillar) {
        return values()[dayPillar.stem()];
    }
}
