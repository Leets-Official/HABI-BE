package com.leets8th.habi.domain.report.client;

import java.math.BigDecimal;

// content: {"chapters": [...]} 모양의 JSON
// costKrw: 이 호출의 실제 비용(원). 가격은 모델마다 달라 LlmClient 구현이 계산
public record LlmResponse(String content, int inputTokens, int outputTokens, BigDecimal costKrw) {

    // 리포트 내용이 로그에 남지 않게 함
    @Override
    public String toString() {
        return "LlmResponse[inputTokens=%d, outputTokens=%d]".formatted(inputTokens, outputTokens);
    }
}
