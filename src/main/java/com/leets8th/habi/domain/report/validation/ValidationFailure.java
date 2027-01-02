package com.leets8th.habi.domain.report.validation;

// 검사에 걸린 이유. 로그와 AI 요청에 쓰이므로 reason에 리포트 본문을 넣지 않음
public record ValidationFailure(ValidationRule rule, String chapterId, String reason) {

    // 다시 쓸 때 프롬프트 끝에 붙이는 문장 (프롬프트 설계 12절)
    public String toPrompt() {
        return "%s: %s — %s".formatted(rule.getLabel(), chapterId, reason);
    }
}
