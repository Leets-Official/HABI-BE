package com.leets8th.habi.global.error;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

// 에러 종류 목록. 응답의 code는 enum 이름(예: INVALID_DATE)을 그대로 사용
@Getter
@RequiredArgsConstructor
public enum ErrorStatus {

    // 공통
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다."),
    AUTH_REQUIRED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "접근 권한이 없습니다."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "찾을 수 없습니다."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 요청입니다."),
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버에 문제가 발생했습니다."),

    // 로그인·가입
    KAKAO_LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "카카오 로그인에 실패했습니다. 다시 로그인해 주세요."),
    KAKAO_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "카카오 로그인을 잠시 사용할 수 없습니다."),
    TERMS_REQUIRED(HttpStatus.BAD_REQUEST, "필수 약관과 만 14세 이상 확인이 필요합니다."),

    // 생년월일·출생시간 입력 (400)
    INVALID_DATE(HttpStatus.BAD_REQUEST, "날짜가 올바르지 않습니다."),
    OUT_OF_RANGE(HttpStatus.BAD_REQUEST, "입력할 수 있는 날짜 범위가 아닙니다."),
    INVALID_LEAP_MONTH(HttpStatus.BAD_REQUEST, "입력한 달에는 윤달이 없어요. 평달인지 확인해 주세요."),
    INVALID_TIME(HttpStatus.BAD_REQUEST, "출생시간이 올바르지 않습니다."),
    BIRTH_TIME_GAP(HttpStatus.BAD_REQUEST, "해당 날짜에는 표준시 변경으로 입력한 시간이 존재하지 않아요."),
    BIRTH_TIME_OVERLAP(HttpStatus.BAD_REQUEST, "당시 표준시 변경으로 같은 시간이 두 번 존재해요."),

    // 계산 (500)
    CALC_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "계산에 실패했습니다.");

    private final HttpStatus httpStatus;
    private final String message;

    public String getCode() {
        return name();
    }
}
