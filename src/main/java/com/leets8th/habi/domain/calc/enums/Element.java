package com.leets8th.habi.domain.calc.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

// 오행. 천적을 순서로 계산하므로 순서를 바꾸면 안 됨
@Getter
@RequiredArgsConstructor
public enum Element {

    WOOD("목", "8~9월"),
    FIRE("화", "10~11월"),
    EARTH("토", "2~3월"),
    METAL("금", "4~5월"),
    WATER("수", "6~7월");

    private final String koreanName;

    // 2027년 주목 시기
    private final String focusPeriod;

    // 천적: 나를 극하는 오행 (목 → 금)
    public Element rival() {
        return values()[(ordinal() + 3) % 5];
    }
}
