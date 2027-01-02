package com.leets8th.habi.domain.saju;

// 음력 날짜. 음력 2월 30일처럼 양력에 없는 날짜가 있어서 LocalDate를 쓸 수 없음
public record LunarDate(int year, int month, int day, boolean leapMonth) {

    // 생일이 로그에 남지 않게 함
    @Override
    public String toString() {
        return "LunarDate[hidden]";
    }
}
