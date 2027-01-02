package com.leets8th.habi.domain.report.dto;

import com.leets8th.habi.domain.report.client.LlmRequest;
import com.leets8th.habi.domain.report.client.LlmResponse;
import com.leets8th.habi.domain.report.enums.ValidationResult;

// 비용을 기록할 AI 호출 1번. 응답을 받지 못했으면 response와 validationResult가 null
public record LlmCall(LlmRequest request, LlmResponse response, String model, int durationMs,
                      ValidationResult validationResult) {
}
