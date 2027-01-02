package com.leets8th.habi.domain.report.client;

// AI 제공사와의 경계. 제공사가 정해지면 이 인터페이스의 구현만 바꿈
public interface LlmClient {

    // 묶음 1개를 생성. 실패하면 예외를 던짐
    // 기다리는 중에 인터럽트되면 인터럽트 상태를 되살린 뒤 예외를 던져야 함 (서버 종료 때 재시도를 쓰지 않기 위해)
    LlmResponse generate(LlmRequest request);

    String model();
}
