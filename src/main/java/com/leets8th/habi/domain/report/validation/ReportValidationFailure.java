package com.leets8th.habi.domain.report.validation;

// 합친 리포트의 검사 결과. seq: 다시 만들 묶음
public record ReportValidationFailure(int seq, ValidationFailure failure) {
}
