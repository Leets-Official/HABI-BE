package com.leets8th.habi.domain.auth.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalTime;
import java.util.Map;

// 로그인하기 전에 하던 일. 로그인이 끝나면 프론트가 이 값으로 화면을 이어 감
// 상대방 생일은 저장하지 않는 정책이라 칸을 두지 않음. 정의하지 않은 값이 오면 버려짐
public record ReturnDraft(
        @NotBlank @Size(max = 30) String purpose,
        @Size(max = 3) String productCode,
        @Size(max = 64) String contentId,
        @Size(max = 50) String step,
        @Valid SelfInput selfInput,
        @Size(max = 10) Map<@Size(max = 50) String, @Size(max = 500) String> answers
) {

    public record SelfInput(
            @Size(max = 8) String nickname,
            @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}") String birthDate, // 음력 2월 30일은 LocalDate로 못 받음
            @Size(max = 5) String calendarType,
            Boolean leapMonth,
            LocalTime birthTime,
            @Size(max = 4) String mbti
    ) {

        // 생일이 로그에 남지 않게 함
        @Override
        public String toString() {
            return "SelfInput[hidden]";
        }
    }

    @Override
    public String toString() {
        return "ReturnDraft[purpose=" + purpose + "]";
    }
}
