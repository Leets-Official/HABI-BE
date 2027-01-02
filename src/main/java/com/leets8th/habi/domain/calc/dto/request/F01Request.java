package com.leets8th.habi.domain.calc.dto.request;

import com.leets8th.habi.domain.saju.CalendarType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

// 미래 결산 입력
// 음력 2월 30일처럼 양력에 없는 날짜도 받아야 하므로 생일은 String. 자세한 검사는 SajuCalculator가 함
@Schema(example = """
        {
          "birthDate": "2000-01-21",
          "calendarType": "SOLAR",
          "leapMonth": false,
          "birthTime": null,
          "mbti": null
        }
        """)
public record F01Request(
        @NotNull String birthDate,          // yyyy-MM-dd
        @NotNull CalendarType calendarType,
        @NotNull Boolean leapMonth,         // 빠졌을 때 평달로 계산하지 않도록 필수
        String birthTime,                   // HH:mm, 모르면 null
        String mbti                         // 결과에 쓰지 않으므로 어떤 값이 와도 무시
) {

    // 생일이 로그에 남지 않게 함
    @Override
    public String toString() {
        return "F01Request[hidden]";
    }
}
