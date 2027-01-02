package com.leets8th.habi.domain.entitlement.enums;

// 결제로 넘어가기 전 권리 확인 결과 (IN-12)
public enum CheckResult {

    OK,
    ALREADY_OWNED,    // M01·M02를 이미 삼. 차단
    SIMILAR_OWNED,    // M03·M04를 같은 상대로 이미 삼. 안내만 하고 막지 않음
    ORDER_PENDING,    // 끝나지 않은 주문이 있음. 차단
    REWARD_AVAILABLE, // 무료 이용권으로 진행
    SALES_CLOSED      // 판매 준비 중. 차단
}
