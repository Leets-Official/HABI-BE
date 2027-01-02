package com.leets8th.habi.domain.report.repository;

import com.leets8th.habi.domain.report.entity.GenerationChunk;
import com.leets8th.habi.domain.report.entity.GenerationChunkId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GenerationChunkRepository extends JpaRepository<GenerationChunk, GenerationChunkId> {

    List<GenerationChunk> findByIdJobIdOrderByIdSeq(Long jobId);
}
