package com.leets8th.habi.domain.saju;

// 사주의 네 기둥. 확정할 수 없는 기둥은 null
public record SajuChart(SajuPillar year, SajuPillar month, SajuPillar day, SajuPillar hour) {
}
