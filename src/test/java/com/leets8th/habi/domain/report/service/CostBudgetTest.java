package com.leets8th.habi.domain.report.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class CostBudgetTest {

    @Test
    void 상한까지는_쓸_수_있고_넘으면_막는다() {
        CostBudget budget = new CostBudget(won(300), won(100));

        assertThat(budget.reserve(won(200))).isTrue();
        assertThat(budget.isCapHit()).isFalse();
        assertThat(budget.reserve(won(1))).isFalse();
        assertThat(budget.isCapHit()).isTrue();
    }

    @Test
    void 진행_중인_호출의_최대_비용도_함께_계산한다() {
        CostBudget budget = new CostBudget(won(300), won(0));
        budget.reserve(won(200));

        assertThat(budget.reserve(won(200))).isFalse();
    }

    @Test
    void 호출이_끝나면_실제_비용만_남긴다() {
        CostBudget budget = new CostBudget(won(300), won(0));
        budget.reserve(won(200));
        budget.settle(won(200), won(50));

        assertThat(budget.reserve(won(250))).isTrue();
    }

    @Test
    void 이미_상한을_다_썼으면_비용이_0이어도_막는다() {
        assertThat(new CostBudget(won(300), won(300)).reserve(won(0))).isFalse();
    }

    private BigDecimal won(long amount) {
        return BigDecimal.valueOf(amount);
    }
}
