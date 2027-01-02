package com.leets8th.habi.domain.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.leets8th.habi.domain.report.client.FakeLlmClient;
import com.leets8th.habi.domain.report.client.LlmClient;
import com.leets8th.habi.domain.report.client.LlmRequest;
import com.leets8th.habi.domain.report.client.LlmResponse;
import com.leets8th.habi.domain.report.entity.GenerationChunk;
import com.leets8th.habi.domain.report.entity.GenerationJob;
import com.leets8th.habi.domain.report.enums.ChunkStatus;
import com.leets8th.habi.domain.report.enums.JobStatus;
import com.leets8th.habi.domain.report.repository.GenerationChunkRepository;
import com.leets8th.habi.domain.report.repository.GenerationJobRepository;
import com.leets8th.habi.domain.report.repository.ReportRepository;
import com.leets8th.habi.domain.report.service.GenerationStore;
import com.leets8th.habi.domain.report.service.ReportGenerationService;
import com.leets8th.habi.domain.report.service.ReportGenerator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

// 작업 등록부터 리포트 저장까지 실제 DB로 확인
// 묶음을 다른 스레드에서 저장하므로 @Transactional로 되돌릴 수 없어, 테스트가 끝나면 직접 지움
@SpringBootTest
class ReportGenerationFlowTest {

    @Autowired
    private ReportGenerationService generationService;
    @Autowired
    private ReportGenerator reportGenerator;
    @Autowired
    private GenerationStore generationStore;
    @Autowired
    private FakeLlmClient fakeLlmClient;
    @Autowired
    private GenerationJobRepository jobRepository;
    @Autowired
    private GenerationChunkRepository chunkRepository;
    @Autowired
    private ReportRepository reportRepository;
    @Autowired
    private TransactionTemplate transactionTemplate;
    @Autowired
    private JdbcTemplate jdbc;

    private Long memberId;

    @BeforeEach
    void setUp() {
        memberId = jdbc.queryForObject("""
                INSERT INTO member (kakao_id, terms_agreed_at, age_confirmed_at, test_account)
                VALUES (?, now(), now(), true) RETURNING id
                """, Long.class, randomKey());
    }

    @AfterEach
    void tearDown() {
        String orders = " WHERE order_id IN (SELECT id FROM purchase_order WHERE member_id = ?)";
        jdbc.update("DELETE FROM report" + orders, memberId);
        jdbc.update("DELETE FROM generation_job" + orders, memberId); // 묶음은 함께 지워짐
        jdbc.update("DELETE FROM order_input" + orders, memberId);
        jdbc.update("DELETE FROM purchase_order WHERE member_id = ?", memberId);
        jdbc.update("DELETE FROM member WHERE id = ?", memberId);
    }

    @Test
    void 여러_번_요청해도_작업은_하나다() {
        Long orderId = createOrder("M01");

        Long first = request(orderId);
        Long second = request(orderId);

        assertThat(second).isEqualTo(first);
        assertThat(countJobs(orderId)).isEqualTo(1);
        assertThat(chunkRepository.findByIdJobIdOrderByIdSeq(first)).hasSize(2);
    }

    @Test
    void 동시에_요청해도_작업은_하나다() throws Exception {
        Long orderId = createOrder("M03");
        CyclicBarrier barrier = new CyclicBarrier(2);
        Callable<Long> task = () -> {
            barrier.await();
            return request(orderId);
        };

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<Long> first = executor.submit(task);
            Future<Long> second = executor.submit(task);
            assertThat(first.get()).isEqualTo(second.get());
        }
        assertThat(countJobs(orderId)).isEqualTo(1);
    }

    @Test
    void 트랜잭션_밖에서는_등록할_수_없다() {
        Long orderId = createOrder("M01");

        assertThatThrownBy(() -> generationService.requestGeneration(orderId))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void 묶음을_모두_만들면_장을_순서대로_합쳐_리포트로_저장한다() {
        Long orderId = createOrder("M01");
        Long jobId = request(orderId);

        reportGenerator.run(jobId);

        assertThat(findJob(jobId).getStatus()).isEqualTo(JobStatus.SUCCEEDED);
        assertThat(reportRepository.findByOrderId(orderId)).isPresent();
        assertThat(jdbc.queryForList("""
                SELECT chapter ->> 'chapterId'
                FROM report, jsonb_array_elements(content -> 'chapters') WITH ORDINALITY AS c(chapter, no)
                WHERE order_id = ? ORDER BY no
                """, String.class, orderId))
                .isEqualTo(IntStream.rangeClosed(1, 12).mapToObj("C%02d"::formatted).toList());
    }

    @Test
    void 완성된_뒤에_다시_요청해도_새로_만들지_않는다() {
        Long orderId = createOrder("M01");
        Long jobId = request(orderId);
        reportGenerator.run(jobId);

        assertThat(request(orderId)).isEqualTo(jobId);
        assertThat(countJobs(orderId)).isEqualTo(1);
    }

    @Test
    void 중간에_멈춘_작업은_남은_묶음만_만든다() {
        Long orderId = createOrder("M01");
        Long jobId = request(orderId);
        // 1번 묶음까지 저장하고 서버가 꺼진 상황
        LlmRequest firstRequest = generationStore.start(jobId).requests().getFirst();
        generationStore.completeChunk(jobId, 1, fakeLlmClient.generate(firstRequest));
        StubLlmClient llmClient = new StubLlmClient(Set.of());

        new ReportGenerator(generationStore, llmClient).run(jobId);

        assertThat(llmClient.calledSeqs).containsExactly(2);
        assertThat(findJob(jobId).getStatus()).isEqualTo(JobStatus.SUCCEEDED);
        assertThat(reportRepository.findByOrderId(orderId)).isPresent();
    }

    @Test
    void 한_묶음이_실패하면_리포트를_만들지_않고_성공한_묶음은_남긴다() {
        Long orderId = createOrder("M02");
        Long jobId = request(orderId);

        new ReportGenerator(generationStore, new StubLlmClient(Set.of(2))).run(jobId);

        assertThat(findJob(jobId).getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(findJob(jobId).getFinishedAt()).isNotNull();
        assertThat(reportRepository.findByOrderId(orderId)).isEmpty();
        List<GenerationChunk> chunks = chunkRepository.findByIdJobIdOrderByIdSeq(jobId);
        assertThat(chunks).extracting(GenerationChunk::getStatus)
                .containsExactly(ChunkStatus.SUCCEEDED, ChunkStatus.FAILED, ChunkStatus.SUCCEEDED);
    }

    private Long request(Long orderId) {
        return transactionTemplate.execute(status -> generationService.requestGeneration(orderId));
    }

    private GenerationJob findJob(Long jobId) {
        return jobRepository.findById(jobId).orElseThrow();
    }

    private Integer countJobs(Long orderId) {
        return jdbc.queryForObject("SELECT count(*) FROM generation_job WHERE order_id = ?", Integer.class, orderId);
    }

    private Long createOrder(String productCode) {
        Long orderId = jdbc.queryForObject("""
                INSERT INTO purchase_order (order_no, member_id, product_code, amount, status, request_key)
                VALUES (?, ?, ?, 1000, 'PAID', ?) RETURNING id
                """, Long.class, randomKey(), memberId, productCode, randomKey());
        jdbc.update("""
                INSERT INTO order_input (order_id, encrypted_input, analysis, rule_version, target_fingerprint)
                VALUES (?, 'test', '{}', '1.0', ?)
                """, orderId, "a".repeat(64));
        return orderId;
    }

    private String randomKey() {
        return UUID.randomUUID().toString().substring(0, 30);
    }

    // 정해 둔 묶음만 실패하고, 호출된 묶음을 기억하는 AI
    private class StubLlmClient implements LlmClient {

        private final Set<Integer> failingSeqs;
        private final Set<Integer> calledSeqs = ConcurrentHashMap.newKeySet();

        private StubLlmClient(Set<Integer> failingSeqs) {
            this.failingSeqs = failingSeqs;
        }

        @Override
        public LlmResponse generate(LlmRequest request) {
            calledSeqs.add(request.seq());
            if (failingSeqs.contains(request.seq())) {
                throw new IllegalStateException("생성 실패");
            }
            return fakeLlmClient.generate(request);
        }

        @Override
        public String model() {
            return "stub";
        }
    }
}
