package com.leets8th.habi.domain.report.entity;

import com.leets8th.habi.domain.report.enums.JobStatus;
import com.leets8th.habi.global.base.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 리포트를 만드는 작업 1번. 다시 시도하면 같은 주문에 새 작업이 추가됨
// 한 주문에 끝나지 않은 작업은 1건 (uq_job_active)
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GenerationJob extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long orderId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private JobStatus status;

    @Column(nullable = false, precision = 8, scale = 2)
    private BigDecimal costKrw;

    @Column(nullable = false)
    private boolean costCapHit; // true면 사용자가 다시 시도할 수 없음 (D-623)

    @Column(nullable = false, length = 20)
    private String ruleVersion;

    @Column(nullable = false, length = 20)
    private String promptVersion;

    @Column(nullable = false, length = 50)
    private String model;

    private OffsetDateTime finishedAt; // null이면 진행 중

    public GenerationJob(Long orderId, String ruleVersion, String promptVersion, String model) {
        this.orderId = orderId;
        this.status = JobStatus.QUEUED;
        this.costKrw = BigDecimal.ZERO;
        this.ruleVersion = ruleVersion;
        this.promptVersion = promptVersion;
        this.model = model;
    }

    public void start() {
        this.status = JobStatus.RUNNING;
    }

    public void rewrite() {
        this.status = JobStatus.REWRITING;
    }

    // 끝난 상태와 종료 시각은 항상 함께 바뀌어야 함 (DB CHECK)
    public void succeed(OffsetDateTime now) {
        this.status = JobStatus.SUCCEEDED;
        this.finishedAt = now;
    }

    public void fail(boolean costCapHit, OffsetDateTime now) {
        this.status = JobStatus.FAILED;
        this.costCapHit = costCapHit;
        this.finishedAt = now;
    }
}
