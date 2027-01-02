package com.leets8th.habi.domain.report.repository;

// 리포트를 만드는 데 필요한 주문의 값
public record GenerationSource(
        String productCode,
        String analysis,
        String ruleVersion,
        String targetFingerprint
) {

    // 분석값이 로그에 남지 않게 함
    @Override
    public String toString() {
        return "GenerationSource[productCode=%s]".formatted(productCode);
    }
}
