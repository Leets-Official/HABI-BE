package com.leets8th.habi.domain.report.enums;

// 리포트 생성 작업의 상태 (FN-GEN-05)
public enum JobStatus {

    QUEUED,    // 대기
    RUNNING,   // 작성 중
    VERIFYING, // 검수 중
    REWRITING, // 다시 쓰는 중
    SUCCEEDED, // 성공
    FAILED     // 실패
}
