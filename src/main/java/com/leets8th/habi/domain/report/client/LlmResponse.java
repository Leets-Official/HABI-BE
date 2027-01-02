package com.leets8th.habi.domain.report.client;

// content: {"chapters": [...]} 모양의 JSON
public record LlmResponse(String content, int inputTokens, int outputTokens) {

    // 리포트 내용이 로그에 남지 않게 함
    @Override
    public String toString() {
        return "LlmResponse[inputTokens=%d, outputTokens=%d]".formatted(inputTokens, outputTokens);
    }
}
