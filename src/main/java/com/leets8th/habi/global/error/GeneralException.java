package com.leets8th.habi.global.error;

import lombok.Getter;

// 우리가 직접 던지는 공통 예외. 어떤 에러인지 ErrorStatus로 지정
@Getter
public class GeneralException extends RuntimeException {

    private final ErrorStatus errorStatus;

    public GeneralException(ErrorStatus errorStatus) {
        super(errorStatus.getMessage());
        this.errorStatus = errorStatus;
    }
}
