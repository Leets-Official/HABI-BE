package com.leets8th.habi.global.error;

// 오류 응답 형식: { "code": "NOT_FOUND", "message": "찾을 수 없습니다." }
public record ErrorResponse(String code, String message) {

    public static ErrorResponse from(ErrorStatus status) {
        return new ErrorResponse(status.getCode(), status.getMessage());
    }
}
