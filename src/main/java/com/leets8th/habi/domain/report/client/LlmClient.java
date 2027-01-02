package com.leets8th.habi.domain.report.client;

// AI 제공사와의 경계. 제공사가 정해지면 이 인터페이스의 구현만 바꿈
public interface LlmClient {

    // 묶음 1개를 생성. 실패하면 예외를 던짐
    LlmResponse generate(LlmRequest request);

    String model();
}
