package com.leets8th.habi.domain.saju;

import java.time.LocalDate;

// 사주 계산 결과
// base: 시간을 쓰지 않은 사주. 캐릭터·점수용이라 시간을 입력해도 바뀌지 않음
// full: 시간까지 쓴 사주. 자세한 풀이용이고, 시간을 모르면 base와 같음
public record SajuResult(LocalDate solarDate, SajuChart base, SajuChart full) {

    // 생일이 로그에 남지 않게 함
    @Override
    public String toString() {
        return "SajuResult[hidden]";
    }
}
