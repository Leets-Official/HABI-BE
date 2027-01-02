package com.leets8th.habi.domain.report.validation;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

// 리포트 자동 검사 항목 (유료 리포트 프롬프트 설계 11절)
// label은 다시 쓸 때 AI에 알려 주는 이름
@Getter
@RequiredArgsConstructor
public enum ValidationRule {

    CHAPTER("필수 장"),
    FORMAT("형식"),
    EVIDENCE("근거 키"),
    NUMBER("숫자·간지"),
    PLACEHOLDER("자리표시"),
    LENGTH("분량"),
    REPETITION("반복"),
    FORBIDDEN("금지 표현"),
    FICTION_LABEL("가상 표시");

    private final String label;
}
