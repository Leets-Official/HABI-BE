package com.leets8th.habi.domain.saju;

import java.time.LocalDate;
import java.time.LocalTime;

// 검사를 통과한 생일. 날짜는 항상 양력
// time: 태어난 시간을 모르면 null
public record BirthDateTime(LocalDate solarDate, LocalTime time) {

    // 생일이 로그에 남지 않게 함
    @Override
    public String toString() {
        return "BirthDateTime[hidden]";
    }
}
