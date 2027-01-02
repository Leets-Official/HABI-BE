package com.leets8th.habi.domain.report.client;

import java.math.BigDecimal;

// AI 제공사와의 경계. 제공사가 정해지면 이 인터페이스의 구현만 바꿈
public interface LlmClient {

    // 묶음 1개를 생성. 실패하면 예외를 던짐
    // 기다리는 중에 인터럽트되면 인터럽트 상태를 되살린 뒤 예외를 던져야 함 (서버 종료 때 재시도를 쓰지 않기 위해)
    LlmResponse generate(LlmRequest request);

    // 이 요청이 쓸 수 있는 최대 비용(원). 비용 상한을 넘기 전에 멈추는 데 사용하므로 실제보다 작으면 안 됨
    // 예: 입력 글자 수와 최대 출력 토큰 수로 계산
    BigDecimal maxCostKrw(LlmRequest request);

    String model();
}
