package com.leets8th.habi.domain.report.service;

import com.leets8th.habi.domain.report.client.LlmRequest;
import com.leets8th.habi.domain.report.client.LlmResponse;
import com.leets8th.habi.domain.report.dto.GenerationTask;
import com.leets8th.habi.domain.report.dto.LlmCall;
import com.leets8th.habi.domain.report.entity.CostLog;
import com.leets8th.habi.domain.report.entity.GenerationChunk;
import com.leets8th.habi.domain.report.entity.GenerationChunkId;
import com.leets8th.habi.domain.report.entity.GenerationJob;
import com.leets8th.habi.domain.report.entity.Report;
import com.leets8th.habi.domain.report.enums.CostKind;
import com.leets8th.habi.domain.report.enums.JobStatus;
import com.leets8th.habi.domain.report.enums.ReportPlan;
import com.leets8th.habi.domain.report.repository.CostLogRepository;
import com.leets8th.habi.domain.report.repository.GenerationChunkRepository;
import com.leets8th.habi.domain.report.repository.GenerationJobRepository;
import com.leets8th.habi.domain.report.repository.GenerationSource;
import com.leets8th.habi.domain.report.repository.GenerationSourceRepository;
import com.leets8th.habi.domain.report.repository.ReportRepository;
import com.leets8th.habi.domain.report.validation.ReportValidationFailure;
import com.leets8th.habi.domain.report.validation.ReportValidator;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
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
    private final CostLogRepository costLogRepository;
    private final ReportValidator reportValidator;
    private final ReportDataCleaner reportDataCleaner;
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
            requests.add(new LlmRequest(plan, seq, plan.chapterIds(seq), source.analysis(), null));
        }
        BigDecimal spentKrw = jobRepository.sumCostByOrderId(job.getOrderId()).orElse(BigDecimal.ZERO);
        return new GenerationTask(jobId, requests, plan.getCostCapKrw(), spentKrw);
    }

    // AI 호출 1번을 기록하고 작업의 누적 비용에 더함 (FN-OPS-04)
    // 묶음이나 리포트 저장과 다른 트랜잭션이라, 생성이 실패해도 비용 기록은 남음
    public void recordCall(Long jobId, LlmCall call) {
        GenerationJob job = findJob(jobId);
        int retries = findChunk(jobId, call.request().seq()).getRetryCount();
        LlmResponse response = call.response();
        BigDecimal costKrw = response == null ? BigDecimal.ZERO
                : response.costKrw().setScale(2, RoundingMode.UP);

        costLogRepository.save(CostLog.builder()
                .jobId(jobId)
                .productCode(call.request().plan().name())
                .kind(retries == 0 ? CostKind.GENERATE : CostKind.RETRY)
                .model(call.model())
                .promptVersion(job.getPromptVersion())
                .inputTokens(response == null ? 0 : response.inputTokens())
                .outputTokens(response == null ? 0 : response.outputTokens())
                .retries(retries)
                .durationMs(call.durationMs())
                .costKrw(costKrw)
                .validationResult(call.validationResult())
                .build());
        jobRepository.addCost(jobId, costKrw);
    }

    public void completeChunk(Long jobId, int seq, LlmResponse response) {
        findChunk(jobId, seq).succeed(response.content(), response.inputTokens(), response.outputTokens());
    }

    // 실패한 묶음만 다시 만듦. 횟수를 다 썼으면 실패로 저장하고 false
    public boolean retryChunk(Long jobId, int seq) {
        GenerationChunk chunk = findChunk(jobId, seq);
        if (!chunk.retry()) {
            chunk.fail();
            return false;
        }
        jobRepository.updateStatus(jobId, JobStatus.REWRITING);
        return true;
    }

    public void failChunk(Long jobId, int seq) {
        findChunk(jobId, seq).fail();
    }

    public void startVerifying(Long jobId) {
        jobRepository.updateStatus(jobId, JobStatus.VERIFYING);
    }

    // 모든 묶음이 성공하고 전체 검사를 통과했을 때만 리포트를 저장
    // 전체 검사에 걸리면 다시 만들 묶음을 돌려주고, 작업이 끝났으면(성공·실패) 비어 있음
    // costCapHit: 비용 상한 때문에 만들지 못한 묶음이 있으면 true. 사용자가 다시 시도할 수 없게 됨 (D-623)
    public Optional<LlmRequest> finish(Long jobId, boolean costCapHit) {
        GenerationJob job = findJob(jobId);
        List<GenerationChunk> chunks = chunkRepository.findByIdJobIdOrderByIdSeq(jobId);
        if (!chunks.stream().allMatch(GenerationChunk::isSucceeded)) {
            job.fail(costCapHit, OffsetDateTime.now());
            return Optional.empty();
        }
        GenerationSource source = findSource(job);
        ReportPlan plan = ReportPlan.valueOf(source.productCode());
        Optional<ReportValidationFailure> failure = reportValidator.validate(
                plan, chunks.stream().map(GenerationChunk::getContent).toList());
        if (failure.isPresent()) {
            return rewriteChunk(job, chunks, plan, source, failure.get());
        }
        reportRepository.save(new Report(
                job.getOrderId(), merge(source, chunks), source.targetFingerprint()));
        job.succeed(OffsetDateTime.now());
        // 리포트가 저장되지 않으면 삭제도 함께 취소됨
        reportDataCleaner.deleteInput(job.getOrderId());
        return Optional.empty();
    }

    private Optional<LlmRequest> rewriteChunk(GenerationJob job, List<GenerationChunk> chunks, ReportPlan plan,
                                              GenerationSource source, ReportValidationFailure failure) {
        int seq = failure.seq();
        if (!chunks.get(seq - 1).retry()) {
            job.fail(false, OffsetDateTime.now());
            return Optional.empty();
        }
        job.rewrite();
        return Optional.of(new LlmRequest(
                plan, seq, plan.chapterIds(seq), source.analysis(), failure.failure().toPrompt()));
    }

    public void fail(Long jobId) {
        findJob(jobId).fail(false, OffsetDateTime.now());
    }

    // 묶음 순서대로 장을 이어 붙임
    // 분석값은 곧 지워지므로, 화면에 그릴 값(사주 표, 오행 분포 등)은 analysis의 display에서 옮겨 둠
    private String merge(GenerationSource source, List<GenerationChunk> chunks) {
        ObjectNode report = jsonMapper.createObjectNode();
        report.put("product", source.productCode());
        JsonNode display = jsonMapper.readTree(source.analysis()).path("display");
        if (display.isObject()) {
            report.set("display", display);
        }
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
