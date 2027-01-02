package com.leets8th.habi.domain.saju;

// 사주의 네 기둥. 확정할 수 없는 기둥은 null
public record SajuChart(SajuPillar year, SajuPillar month, SajuPillar day, SajuPillar hour) {

    // 생일이 로그에 남지 않게 함. 네 기둥을 알면 생일을 거의 알 수 있음
    @Override
    public String toString() {
        return "SajuChart[hidden]";
    }
}
