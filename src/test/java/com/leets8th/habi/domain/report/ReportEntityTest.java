package com.leets8th.habi.domain.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.leets8th.habi.domain.report.entity.CostLog;
import com.leets8th.habi.domain.report.entity.GenerationChunk;
import com.leets8th.habi.domain.report.entity.GenerationJob;
import com.leets8th.habi.domain.report.entity.Report;
import com.leets8th.habi.domain.report.enums.ChunkStatus;
import com.leets8th.habi.domain.report.enums.CostKind;
import com.leets8th.habi.domain.report.enums.JobStatus;
import com.leets8th.habi.domain.report.repository.CostLogRepository;
import com.leets8th.habi.domain.report.repository.GenerationChunkRepository;
import com.leets8th.habi.domain.report.repository.GenerationJobRepository;
import com.leets8th.habi.domain.report.repository.ReportRepository;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

// 리포트 생성 테이블을 실제 DB로 확인. 회원과 주문은 SQL로 만들고 테스트가 끝나면 되돌림
@SpringBootTest
@Transactional
class ReportEntityTest {

    @Autowired
    private GenerationJobRepository jobRepository;
    @Autowired
    private GenerationChunkRepository chunkRepository;
    @Autowired
    private ReportRepository reportRepository;
    @Autowired
    private CostLogRepository costLogRepository;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private EntityManager entityManager;

    private Long orderId;

    @BeforeEach
    void setUp() {
        String key = UUID.randomUUID().toString().substring(0, 30);
        Long memberId = jdbc.queryForObject("""
                INSERT INTO member (kakao_id, terms_agreed_at, age_confirmed_at, test_account)
                VALUES (?, now(), now(), true) RETURNING id
                """, Long.class, key);
        orderId = jdbc.queryForObject("""
                INSERT INTO purchase_order (order_no, member_id, product_code, amount, status, request_key)
                VALUES (?, ?, 'M01', 1000, 'PAID', ?) RETURNING id
                """, Long.class, key, memberId, key);
    }

    @Test
    void 한_주문에_진행_중인_작업은_하나만_저장된다() {
        jobRepository.saveAndFlush(newJob());

        assertThatThrownBy(() -> jobRepository.saveAndFlush(newJob()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_job_active");
    }

    @Test
    void 실패로_끝난_뒤에는_새_작업을_만들_수_있다() {
        GenerationJob failed = jobRepository.saveAndFlush(newJob());
        failed.fail(true, OffsetDateTime.now());
        // 새 작업의 INSERT가 먼저 나가면 uq_job_active에 걸리므로, 끝난 상태부터 DB에 반영
        jobRepository.flush();
        GenerationJob retry = jobRepository.saveAndFlush(newJob());
        entityManager.clear();

        GenerationJob found = jobRepository.findById(failed.getId()).orElseThrow();
        assertThat(found.getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(found.isCostCapHit()).isTrue();
        assertThat(jobRepository.findByOrderIdAndFinishedAtIsNull(orderId))
                .get().extracting(GenerationJob::getId).isEqualTo(retry.getId());
    }

    @Test
    void 성공한_작업은_진행_중으로_조회되지_않는다() {
        jobRepository.saveAndFlush(newJob()).succeed(OffsetDateTime.now());
        entityManager.flush();

        assertThat(jobRepository.findByOrderIdAndFinishedAtIsNull(orderId)).isEmpty();
    }

    @Test
    void 묶음은_순번대로_조회된다() {
        Long jobId = jobRepository.saveAndFlush(newJob()).getId();
        chunkRepository.saveAllAndFlush(List.of(new GenerationChunk(jobId, 2), new GenerationChunk(jobId, 1)));
        entityManager.clear();

        List<GenerationChunk> chunks = chunkRepository.findByIdJobIdOrderByIdSeq(jobId);
        assertThat(chunks).extracting(chunk -> (int) chunk.getId().seq()).containsExactly(1, 2);
        assertThat(chunks).allSatisfy(chunk -> {
            assertThat(chunk.getStatus()).isEqualTo(ChunkStatus.PENDING);
            assertThat(chunk.getContent()).isNull();
        });
    }

    @Test
    void 리포트를_JSON_객체로_저장하고_공개_ID로_찾는다() {
        Report saved = reportRepository.saveAndFlush(newReport());
        entityManager.clear();

        Report found = reportRepository.findByPublicId(saved.getPublicId()).orElseThrow();
        assertThat(found.getOrderId()).isEqualTo(orderId);
        assertThat(found.getCreatedAt()).isNotNull();
        assertThat(found.getUpdatedAt()).isNotNull();
        // 문자열이 아니라 JSON 객체로 들어갔는지 DB에서 확인
        assertThat(jdbc.queryForObject("SELECT content ->> 'product' FROM report WHERE id = ?",
                String.class, saved.getId())).isEqualTo("M01");
    }

    @Test
    void 한_주문에_리포트는_하나만_저장된다() {
        reportRepository.saveAndFlush(newReport());

        assertThatThrownBy(() -> reportRepository.saveAndFlush(newReport()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 검사_전에_실패한_호출도_비용을_기록한다() {
        Long jobId = jobRepository.saveAndFlush(newJob()).getId();
        costLogRepository.saveAndFlush(CostLog.builder()
                .jobId(jobId).productCode("M01").kind(CostKind.GENERATE)
                .model("fake").promptVersion("0.1")
                .inputTokens(1200).outputTokens(0).durationMs(350)
                .costKrw(new BigDecimal("12.34"))
                .build());
        entityManager.clear();

        assertThat(costLogRepository.findByJobIdOrderById(jobId)).singleElement().satisfies(log -> {
            assertThat(log.getCostKrw()).isEqualByComparingTo("12.34");
            assertThat(log.getCalls()).isEqualTo((short) 1);
            assertThat(log.getValidationResult()).isNull();
        });
    }

    private GenerationJob newJob() {
        return new GenerationJob(orderId, "1.0", "0.1", "fake");
    }

    private Report newReport() {
        return new Report(orderId, "{\"product\": \"M01\", \"chapters\": []}", "a".repeat(64));
    }
}
