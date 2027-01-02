package com.leets8th.habi.domain.report.service;

import com.leets8th.habi.domain.report.client.LlmRequest;
import com.leets8th.habi.domain.report.client.LlmResponse;
import com.leets8th.habi.domain.report.dto.GenerationTask;
import com.leets8th.habi.domain.report.entity.GenerationChunk;
import com.leets8th.habi.domain.report.entity.GenerationChunkId;
import com.leets8th.habi.domain.report.entity.GenerationJob;
import com.leets8th.habi.domain.report.entity.Report;
import com.leets8th.habi.domain.report.enums.ReportPlan;
import com.leets8th.habi.domain.report.repository.GenerationChunkRepository;
import com.leets8th.habi.domain.report.repository.GenerationJobRepository;
import com.leets8th.habi.domain.report.repository.GenerationSource;
import com.leets8th.habi.domain.report.repository.GenerationSourceRepository;
import com.leets8th.habi.domain.report.repository.ReportRepository;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

// 생성 단계마다 DB에 저장하는 짧은 트랜잭션들. AI 호출은 이 밖(ReportGenerator)에서 함
@Service
@RequiredArgsConstructor
@Transactional
public class GenerationStore {

    private final GenerationJobRepository jobRepository;
    private final GenerationChunkRepository chunkRepository;
    private final GenerationSourceRepository sourceRepository;
    private final ReportRepository reportRepository;
    private final JsonMapper jsonMapper;

    // 이미 성공한 묶음은 빼고 돌려주므로, 중간에 멈췄던 작업도 이어서 할 수 있음
    public GenerationTask start(Long jobId) {
        GenerationJob job = findJob(jobId);
        GenerationSource source = findSource(job);
        ReportPlan plan = ReportPlan.valueOf(source.productCode());
        job.start();

        List<LlmRequest> requests = new ArrayList<>();
        for (GenerationChunk chunk : chunkRepository.findByIdJobIdOrderByIdSeq(jobId)) {
            if (chunk.isSucceeded()) {
                continue;
            }
            chunk.start();
            int seq = chunk.getId().seq();
            requests.add(new LlmRequest(plan, seq, plan.chapterIds(seq), source.analysis()));
        }
        return new GenerationTask(jobId, requests);
    }

    public void completeChunk(Long jobId, int seq, LlmResponse response) {
        findChunk(jobId, seq).succeed(response.content(), response.inputTokens(), response.outputTokens());
    }

    public void failChunk(Long jobId, int seq) {
        findChunk(jobId, seq).fail();
    }

    // 모든 묶음이 성공했을 때만 리포트를 만듦. 하나라도 실패하면 리포트 없이 실패로 끝남
    // TODO 자동 검사, 실패한 묶음 재시도, 비용 기록은 다음 이슈에서 추가
    public void finish(Long jobId) {
        GenerationJob job = findJob(jobId);
        List<GenerationChunk> chunks = chunkRepository.findByIdJobIdOrderByIdSeq(jobId);
        if (!chunks.stream().allMatch(GenerationChunk::isSucceeded)) {
            job.fail(false, OffsetDateTime.now());
            return;
        }
        GenerationSource source = findSource(job);
        reportRepository.save(new Report(
                job.getOrderId(), merge(source.productCode(), chunks), source.targetFingerprint()));
        job.succeed(OffsetDateTime.now());
    }

    public void fail(Long jobId) {
        findJob(jobId).fail(false, OffsetDateTime.now());
    }

    // 묶음 순서대로 장을 이어 붙임
    private String merge(String productCode, List<GenerationChunk> chunks) {
        ObjectNode report = jsonMapper.createObjectNode();
        report.put("product", productCode);
        ArrayNode chapters = report.putArray("chapters");
        for (GenerationChunk chunk : chunks) {
            for (JsonNode chapter : jsonMapper.readTree(chunk.getContent()).path("chapters")) {
                chapters.add(chapter);
            }
        }
        return jsonMapper.writeValueAsString(report);
    }

    private GenerationJob findJob(Long jobId) {
        return jobRepository.findById(jobId)
                .orElseThrow(() -> new IllegalStateException("생성 작업이 없습니다. jobId=" + jobId));
    }

    private GenerationChunk findChunk(Long jobId, int seq) {
        return chunkRepository.findById(new GenerationChunkId(jobId, (short) seq))
                .orElseThrow(() -> new IllegalStateException("생성 묶음이 없습니다. jobId=" + jobId + ", seq=" + seq));
    }

    private GenerationSource findSource(GenerationJob job) {
        return sourceRepository.findByOrderId(job.getOrderId())
                .orElseThrow(() -> new IllegalStateException("주문 입력값이 없습니다. orderId=" + job.getOrderId()));
    }
}
