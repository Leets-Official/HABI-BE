package com.leets8th.habi.domain.report.repository;

import com.leets8th.habi.domain.report.entity.GenerationChunk;
import com.leets8th.habi.domain.report.entity.GenerationChunkId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface GenerationChunkRepository extends JpaRepository<GenerationChunk, GenerationChunkId> {

    List<GenerationChunk> findByIdJobIdOrderByIdSeq(Long jobId);

    // 이 주문의 모든 작업에서 묶음의 글만 지움. 상태와 토큰 수는 기록으로 남김
    @Modifying
    @Query("""
            update GenerationChunk c set c.content = null
            where c.id.jobId in (select j.id from GenerationJob j where j.orderId = :orderId)
            """)
    int clearContentByOrderId(Long orderId);
}
