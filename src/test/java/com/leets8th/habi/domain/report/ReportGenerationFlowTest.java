package com.leets8th.habi.domain.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.leets8th.habi.domain.report.client.FakeLlmClient;
import com.leets8th.habi.domain.report.client.LlmClient;
import com.leets8th.habi.domain.report.client.LlmRequest;
import com.leets8th.habi.domain.report.client.LlmResponse;
import com.leets8th.habi.domain.report.entity.CostLog;
import com.leets8th.habi.domain.report.entity.GenerationChunk;
import com.leets8th.habi.domain.report.entity.GenerationJob;
import com.leets8th.habi.domain.report.enums.ChunkStatus;
import com.leets8th.habi.domain.report.enums.CostKind;
import com.leets8th.habi.domain.report.enums.JobStatus;
import com.leets8th.habi.domain.report.enums.ReportPlan;
import com.leets8th.habi.domain.report.enums.ValidationResult;
import com.leets8th.habi.domain.report.repository.CostLogRepository;
import com.leets8th.habi.domain.report.repository.GenerationChunkRepository;
import com.leets8th.habi.domain.report.repository.GenerationJobRepository;
import com.leets8th.habi.domain.report.repository.ReportRepository;
import com.leets8th.habi.domain.report.service.ChunkGenerator;
import com.leets8th.habi.domain.report.service.CostSummaryService;
import com.leets8th.habi.domain.report.service.GenerationStore;
import com.leets8th.habi.domain.report.service.ReportGenerationService;
import com.leets8th.habi.domain.report.service.ReportGenerator;
import com.leets8th.habi.domain.report.validation.ChunkValidator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.BiFunction;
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
    private ChunkValidator chunkValidator;
    @Autowired
    private GenerationJobRepository jobRepository;
    @Autowired
    private GenerationChunkRepository chunkRepository;
    @Autowired
    private ReportRepository reportRepository;
    @Autowired
    private CostLogRepository costLogRepository;
    @Autowired
    private CostSummaryService costSummaryService;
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
        jdbc.update("DELETE FROM cost_log WHERE job_id IN (SELECT id FROM generation_job" + orders + ")", memberId);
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
        StubLlmClient llmClient = new StubLlmClient((seq, call) -> null);

        run(jobId, llmClient);

        assertThat(llmClient.requests).extracting(LlmRequest::seq).containsExactly(2);
        assertThat(findJob(jobId).getStatus()).isEqualTo(JobStatus.SUCCEEDED);
        assertThat(reportRepository.findByOrderId(orderId)).isPresent();
    }

    @Test
    void 계속_실패하는_묶음은_두_번까지만_다시_만들고_성공한_묶음은_남긴다() {
        Long orderId = createOrder("M02");
        Long jobId = request(orderId);
        StubLlmClient llmClient = new StubLlmClient((seq, call) -> {
            if (seq == 2) {
                throw new IllegalStateException("생성 실패");
            }
            return null;
        });

        run(jobId, llmClient);

        assertThat(llmClient.countCalls(2)).isEqualTo(3); // 처음 1번 + 재시도 2번
        assertThat(llmClient.countCalls(1)).isEqualTo(1);
        assertThat(findJob(jobId).getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(findJob(jobId).getFinishedAt()).isNotNull();
        assertThat(reportRepository.findByOrderId(orderId)).isEmpty();
        assertThat(chunkRepository.findByIdJobIdOrderByIdSeq(jobId)).extracting(GenerationChunk::getStatus)
                .containsExactly(ChunkStatus.SUCCEEDED, ChunkStatus.FAILED, ChunkStatus.SUCCEEDED);
    }

    @Test
    void 검사에_걸린_묶음은_이유를_알려_주고_다시_만든다() {
        Long orderId = createOrder("M01");
        Long jobId = request(orderId);
        StubLlmClient llmClient = new StubLlmClient((seq, call) -> seq == 2 && call == 1 ? "{}" : null);

        run(jobId, llmClient);

        assertThat(findJob(jobId).getStatus()).isEqualTo(JobStatus.SUCCEEDED);
        assertThat(llmClient.requests).filteredOn(request -> request.seq() == 2)
                .extracting(LlmRequest::rewriteReason)
                .containsExactly(null, "필수 장: C09 — 요청한 장만 순서대로 한 번씩 있어야 함");
        assertThat(chunkRepository.findByIdJobIdOrderByIdSeq(jobId))
                .extracting(chunk -> (int) chunk.getRetryCount()).containsExactly(0, 1);
    }

    @Test
    void 금지_표현이_두_번_나오면_더_시도하지_않는다() {
        Long orderId = createOrder("M01");
        Long jobId = request(orderId);
        StubLlmClient llmClient = new StubLlmClient((seq, call) -> seq == 1
                ? fake(ReportPlan.M01, 1).replace("개발용으로 만든", "안 보면 후회할") : null);

        run(jobId, llmClient);

        assertThat(llmClient.countCalls(1)).isEqualTo(2);
        assertThat(findJob(jobId).getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(reportRepository.findByOrderId(orderId)).isEmpty();
    }

    @Test
    void 합친_뒤_검사에_걸리면_그_묶음만_다시_만든다() {
        Long orderId = createOrder("M01");
        Long jobId = request(orderId);
        // 두 묶음의 첫 문장을 같게 만들어 반복 검사에 걸리게 함
        String repeated = "새로운 일을 시작할 때에는 먼저 주변을 찬찬히 살펴보고 나서 움직이는 편이에요.";
        StubLlmClient llmClient = new StubLlmClient((seq, call) -> {
            String content = fake(ReportPlan.M01, seq);
            String marker = seq == 1 ? " C01 장의 1번째 가짜 문장이에요." : " C09 장의 1번째 가짜 문장이에요.";
            return call == 1 ? content.replace(marker, " " + repeated) : null;
        });

        run(jobId, llmClient);

        assertThat(findJob(jobId).getStatus()).isEqualTo(JobStatus.SUCCEEDED);
        assertThat(llmClient.countCalls(1)).isEqualTo(1);
        assertThat(llmClient.countCalls(2)).isEqualTo(2);
        assertThat(reportRepository.findByOrderId(orderId)).isPresent();
    }

    @Test
    void 실패한_호출까지_호출마다_비용을_기록한다() {
        Long orderId = createOrder("M01");
        Long jobId = request(orderId);
        // 2번 묶음: 첫 번째는 응답 없음, 두 번째는 검사 탈락, 세 번째는 통과
        StubLlmClient llmClient = new StubLlmClient((seq, call) -> {
            if (seq == 2 && call == 1) {
                throw new IllegalStateException("생성 실패");
            }
            return seq == 2 && call == 2 ? "{}" : null;
        }, "10.50");

        run(jobId, llmClient);

        List<CostLog> logs = costLogRepository.findByJobIdOrderById(jobId);
        assertThat(logs).hasSize(4);
        assertThat(logs).filteredOn(log -> log.getKind() == CostKind.RETRY)
                .extracting(CostLog::getValidationResult)
                .containsExactly(ValidationResult.FAIL, ValidationResult.PASS);
        assertThat(logs).filteredOn(log -> log.getValidationResult() == null).singleElement()
                .satisfies(log -> assertThat(log.getCostKrw()).isEqualByComparingTo("0"));
        assertThat(findJob(jobId).getStatus()).isEqualTo(JobStatus.SUCCEEDED);
        assertThat(findJob(jobId).getCostKrw()).isEqualByComparingTo("31.50");
    }

    @Test
    void 비용_상한을_넘기_전에_멈추고_기록은_남긴다() {
        Long orderId = createOrder("M01"); // 상한 300원
        Long jobId = request(orderId);
        // 두 묶음을 한 번씩 만들면 240원. 2번 묶음을 다시 만들면 360원이라 호출하지 않아야 함
        StubLlmClient llmClient = new StubLlmClient((seq, call) -> seq == 2 ? "{}" : null, "120");

        run(jobId, llmClient);

        GenerationJob job = findJob(jobId);
        assertThat(llmClient.requests).hasSize(2);
        assertThat(job.getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(job.isCostCapHit()).isTrue();
        assertThat(job.getCostKrw()).isEqualByComparingTo("240");
        assertThat(costLogRepository.findByJobIdOrderById(jobId)).hasSize(2);
        assertThat(reportRepository.findByOrderId(orderId)).isEmpty();
    }

    @Test
    void 하루_비용은_한국_시간_0시부터_더한다() {
        Long jobId = request(createOrder("M01"));
        insertCost(jobId, "1", "2099-01-01T23:59:59+09:00");
        insertCost(jobId, "20", "2099-01-02T00:00:00+09:00");
        insertCost(jobId, "300", "2099-01-02T23:59:59+09:00");
        insertCost(jobId, "4000", "2099-01-03T00:00:00+09:00");

        assertThat(costSummaryService.dailyTotal(LocalDate.of(2099, 1, 2))).isEqualByComparingTo("320");
        assertThat(costSummaryService.dailyTotal(LocalDate.of(2099, 1, 10))).isEqualByComparingTo("0");
    }

    @Test
    void 리포트가_완성되면_입력값과_묶음의_글을_지우고_화면용_값만_남긴다() {
        Long orderId = createOrder("M01");
        jdbc.update("""
                UPDATE order_input SET analysis = '{"display": {"animal": "곰"}, "pillars": "비공개"}' WHERE order_id = ?
                """, orderId);
        Long jobId = request(orderId);

        reportGenerator.run(jobId);

        assertThat(countInputs(orderId)).isZero();
        assertThat(chunkRepository.findByIdJobIdOrderByIdSeq(jobId)).allSatisfy(chunk -> {
            assertThat(chunk.getStatus()).isEqualTo(ChunkStatus.SUCCEEDED);
            assertThat(chunk.getContent()).isNull();
        });
        assertThat(jdbc.queryForObject("SELECT content -> 'display' ->> 'animal' FROM report WHERE order_id = ?",
                String.class, orderId)).isEqualTo("곰");
        assertThat(reportRepository.findByOrderId(orderId).orElseThrow().getContent()).doesNotContain("비공개");
    }

    @Test
    void 생성에_실패하면_다시_만들_수_있게_입력값을_남긴다() {
        Long orderId = createOrder("M01");
        Long jobId = request(orderId);

        run(jobId, new StubLlmClient((seq, call) -> "{}"));

        assertThat(findJob(jobId).getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(countInputs(orderId)).isEqualTo(1);
    }

    private Integer countInputs(Long orderId) {
        return jdbc.queryForObject("SELECT count(*) FROM order_input WHERE order_id = ?", Integer.class, orderId);
    }

    private void insertCost(Long jobId, String costKrw, String createdAt) {
        jdbc.update("""
                INSERT INTO cost_log (job_id, product_code, kind, model, prompt_version, cost_krw, created_at)
                VALUES (?, 'M01', 'GENERATE', 'test', '0.1', CAST(? AS numeric), CAST(? AS timestamptz))
                """, jobId, costKrw, createdAt);
    }

    private void run(Long jobId, LlmClient llmClient) {
        new ReportGenerator(generationStore, new ChunkGenerator(generationStore, llmClient, chunkValidator))
                .run(jobId);
    }

    private String fake(ReportPlan plan, int seq) {
        return fakeLlmClient.generate(new LlmRequest(plan, seq, plan.chapterIds(seq), "{}", null)).content();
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

    // 묶음 번호와 그 묶음의 호출 횟수에 따라 정해 둔 응답을 주는 AI. null이면 정상 응답
    private class StubLlmClient implements LlmClient {

        private final BiFunction<Integer, Integer, String> script;
        private final BigDecimal costKrw; // 호출 1번의 비용
        private final List<LlmRequest> requests = new CopyOnWriteArrayList<>();

        private StubLlmClient(BiFunction<Integer, Integer, String> script) {
            this(script, "0");
        }

        private StubLlmClient(BiFunction<Integer, Integer, String> script, String costKrw) {
            this.script = script;
            this.costKrw = new BigDecimal(costKrw);
        }

        @Override
        public LlmResponse generate(LlmRequest request) {
            requests.add(request);
            String content = script.apply(request.seq(), countCalls(request.seq()));
            return new LlmResponse(
                    content == null ? fakeLlmClient.generate(request).content() : content, 100, 200, costKrw);
        }

        @Override
        public BigDecimal maxCostKrw(LlmRequest request) {
            return costKrw;
        }

        @Override
        public String model() {
            return "stub";
        }

        private int countCalls(int seq) {
            return (int) requests.stream().filter(request -> request.seq() == seq).count();
        }
    }
}
