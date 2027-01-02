package com.leets8th.habi.domain.report.validation;

import java.util.List;

// 장 1개의 기준. evidence의 *는 그 뒤에 무엇이 와도 됨 (예: A.tg.* → A.tg.재성)
public record ChapterSpec(String chapterId, int targetLength, List<String> evidence, List<FieldRule> fields,
                          boolean fictionLabelRequired) {

    // 장별 최소는 목표의 60%. 표본 검수 뒤 조정 (D-634)
    public int minLength() {
        return targetLength * 60 / 100;
    }

    public boolean allowsEvidence(String key) {
        return evidence.stream().anyMatch(allowed -> allowed.endsWith("*")
                ? key.length() >= allowed.length() && key.startsWith(allowed.substring(0, allowed.length() - 1))
                : key.equals(allowed));
    }
}
