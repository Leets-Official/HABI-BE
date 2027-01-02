package com.leets8th.habi.domain.report.service;

import java.math.BigDecimal;

// 주문 1건의 남은 비용 (FN-GEN-04). 묶음을 동시에 만들어도 합계가 상한을 넘지 않게 함
// 호출 전에 최대 비용을 잡아 두고, 끝나면 실제 비용으로 바꿈
class CostBudget {

    private final BigDecimal cap;
    private BigDecimal used; // 쓴 비용 + 진행 중인 호출에 잡아 둔 비용
    private boolean capHit;

    CostBudget(BigDecimal cap, BigDecimal spent) {
        this.cap = cap;
        this.used = spent;
    }

    // false면 상한 때문에 호출할 수 없음
    synchronized boolean reserve(BigDecimal maxCost) {
        if (used.compareTo(cap) >= 0 || used.add(maxCost).compareTo(cap) > 0) {
            capHit = true;
            return false;
        }
        used = used.add(maxCost);
        return true;
    }

    synchronized void settle(BigDecimal maxCost, BigDecimal actualCost) {
        used = used.subtract(maxCost).add(actualCost);
    }

    synchronized boolean isCapHit() {
        return capHit;
    }
}
