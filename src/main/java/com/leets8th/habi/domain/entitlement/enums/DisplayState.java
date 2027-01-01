package com.leets8th.habi.domain.entitlement.enums;

// 주문·결제·권리·생성 상태를 합친 표시 상태 (STEP 11 05절). 프론트는 이 값만 보고 화면을 고름
public enum DisplayState {

    NONE,          // 미보유
    PAY_CHECKING,  // 결제 확인 중
    PAY_HOLD,      // 금액 확인 필요, 결제 취소 처리 중
    REWARD_UNUSED, // 쓰지 않은 이용권 있음
    MAKING,        // 만드는 중
    RECOVERING,    // 다시 준비 중
    READY_NEW,     // 새 리포트
    READY,         // 보관 중
    REFUNDED;      // 환불 완료

    // 지금 진행 중이거나 볼 수 있는 상태
    public boolean isActive() {
        return this != NONE && this != REFUNDED;
    }
}
