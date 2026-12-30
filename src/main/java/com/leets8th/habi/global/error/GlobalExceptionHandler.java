package com.leets8th.habi.global.error;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

// 컨트롤러에서 발생한 예외를 잡아 ErrorResponse 형식으로 응답
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // 우리가 직접 던진 예외. 서버 오류(5xx)는 원인 추적을 위해 로그를 남김
    @ExceptionHandler(GeneralException.class)
    public ResponseEntity<ErrorResponse> handleGeneral(GeneralException e) {
        ErrorStatus status = e.getErrorStatus();
        if (status.getHttpStatus().is5xxServerError()) {
            log.error("Server error: {}", status.getCode(), e);
        }
        return toResponse(status);
    }

    // 요청값이 잘못됨 (검증 실패, JSON 오류, 타입 불일치, 필수 파라미터 누락)
    @ExceptionHandler({
            MethodArgumentNotValidException.class,
            HandlerMethodValidationException.class,
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class
    })
    public ResponseEntity<ErrorResponse> handleInvalidInput(Exception e) {
        return toResponse(ErrorStatus.INVALID_INPUT);
    }

    // 없는 주소
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(NoResourceFoundException e) {
        return toResponse(ErrorStatus.NOT_FOUND);
    }

    // 지원하지 않는 HTTP 메서드
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotAllowed(HttpRequestMethodNotSupportedException e) {
        return toResponse(ErrorStatus.METHOD_NOT_ALLOWED);
    }

    // 위에서 잡지 못한 나머지 모든 예외
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception e) {
        log.error("Unexpected error", e);
        return toResponse(ErrorStatus.INTERNAL_SERVER_ERROR);
    }

    private ResponseEntity<ErrorResponse> toResponse(ErrorStatus status) {
        return ResponseEntity
                .status(status.getHttpStatus())
                .body(ErrorResponse.from(status));
    }
}
