package com.leets8th.habi.domain.report.entity;

import jakarta.persistence.Embeddable;
import java.io.Serializable;

// seq: 묶음 순번. M01은 1~2, 나머지 상품은 1~3
@Embeddable
public record GenerationChunkId(Long jobId, short seq) implements Serializable {
}
