package com.leets8th.habi.domain.report.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

// 보관 기간 (서비스 정책 3절). 배포 환경에서 habi.report.* 값으로 바꿀 수 있음
// logRetentionDays: 비용·생성 기록. expiredInputDays: 결제되지 않고 만료된 주문의 입력값
@ConfigurationProperties("habi.report")
public record ReportProperties(
        @DefaultValue("365") int logRetentionDays,
        @DefaultValue("1") int expiredInputDays
) {
}
