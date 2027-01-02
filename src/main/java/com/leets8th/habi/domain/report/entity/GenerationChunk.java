package com.leets8th.habi.domain.report.entity;

import com.leets8th.habi.domain.report.enums.ChunkStatus;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

// 리포트를 나눠 만드는 묶음 1개. 실패한 묶음만 다시 만들기 위해 따로 저장 (FN-GEN-02, 04)
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GenerationChunk {

    private static final int MAX_RETRY = 2; // 처음 1번을 뺀 횟수 (FN-GEN-04)

    @EmbeddedId
    private GenerationChunkId id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ChunkStatus status;

    @Column(nullable = false)
    private short retryCount; // 처음 1번을 뺀 재시도 횟수. 최대 2

    @Column(nullable = false)
    private int inputTokens;

    @Column(nullable = false)
    private int outputTokens;

    @JdbcTypeCode(SqlTypes.JSON)
    private String content; // 성공하기 전에는 null

    public GenerationChunk(Long jobId, int seq) {
        this.id = new GenerationChunkId(jobId, (short) seq);
        this.status = ChunkStatus.PENDING;
    }

    public void start() {
        this.status = ChunkStatus.RUNNING;
    }

    public void succeed(String content, int inputTokens, int outputTokens) {
        this.status = ChunkStatus.SUCCEEDED;
        this.content = content;
        this.inputTokens = inputTokens;
        this.outputTokens = outputTokens;
    }

    // 다시 만들 수 있으면 횟수를 늘리고 true
    public boolean retry() {
        if (retryCount >= MAX_RETRY) {
            return false;
        }
        this.retryCount++;
        this.status = ChunkStatus.RUNNING;
        return true;
    }

    public void fail() {
        this.status = ChunkStatus.FAILED;
    }

    public boolean isSucceeded() {
        return status == ChunkStatus.SUCCEEDED;
    }
}
