package com.leets8th.habi.domain.report.entity;

import com.leets8th.habi.domain.report.enums.CostKind;
import com.leets8th.habi.domain.report.enums.ValidationResult;
import com.leets8th.habi.global.base.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

// AI 호출 1번의 비용 기록. 실패한 호출도 남김 (FN-OPS-04)
// 생일, 실명, 고민, 리포트 내용은 넣지 않음
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CostLog extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long jobId;

    // TODO #11이 합쳐지면 ProductCode로 변경
    @Column(nullable = false, length = 3)
    private String productCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CostKind kind;

    @Column(nullable = false, length = 50)
    private String model;

    @Column(nullable = false, length = 20)
    private String promptVersion;

    @Column(nullable = false)
    private int inputTokens;

    @Column(nullable = false)
    private int outputTokens;

    @Column(nullable = false)
    private short calls;

    @Column(nullable = false)
    private short retries;

    @Column(nullable = false)
    private int durationMs;

    @Column(nullable = false, precision = 8, scale = 2)
    private BigDecimal costKrw;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private ValidationResult validationResult; // 검사 전에 실패하면 null

    @Builder
    private CostLog(Long jobId, String productCode, CostKind kind, String model, String promptVersion,
                    int inputTokens, int outputTokens, int retries, int durationMs, BigDecimal costKrw,
                    ValidationResult validationResult) {
        this.jobId = jobId;
        this.productCode = productCode;
        this.kind = kind;
        this.model = model;
        this.promptVersion = promptVersion;
        this.inputTokens = inputTokens;
        this.outputTokens = outputTokens;
        this.calls = 1; // 호출마다 1행
        this.retries = (short) retries;
        this.durationMs = durationMs;
        this.costKrw = costKrw;
        this.validationResult = validationResult;
    }
}
