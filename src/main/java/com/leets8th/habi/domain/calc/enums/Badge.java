package com.leets8th.habi.domain.calc.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

// 배지 10개. 위에 있을수록 먼저 고르므로 순서를 바꾸면 안 됨
// 이름과 설명은 공개 저장소에 올리면 안 되므로 원고에서 찾음
@Getter
@RequiredArgsConstructor
public enum Badge {

    ALL_ELEMENTS("오행 풀세트"),
    SINGLE_ELEMENT("단일 오행 집중"),
    DOUBLE_ELEMENTS("최다 2개 공동"),
    YIN_YANG_BALANCE("음양 균등"),
    DOHWA("도화"),
    YEOKMA("역마"),
    HWAGAE("화개"),
    JANGSEONG("장성"),
    CHEONEUL("천을귀인"),
    MUNCHANG("문창귀인");

    // 원고에서 배지를 찾는 값
    private final String condition;
}
