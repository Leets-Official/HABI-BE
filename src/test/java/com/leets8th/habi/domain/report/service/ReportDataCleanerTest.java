package com.leets8th.habi.domain.report.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

// 삭제 조건을 실제 DB로 확인. 데이터는 SQL로 만들고 테스트가 끝나면 되돌림
@SpringBootTest
@Transactional
class ReportDataCleanerTest {

    @Autowired
    private ReportDataCleaner reportDataCleaner;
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

    // 주문 상태 | 상태가 바뀐 지 며칠 | 입력값이 남는지
    @ParameterizedTest(name = "{0} {1}일 전 -> 남음 {2}")
    @CsvSource({"PENDING, 2, true", "HOLD, 2, true", "PAID, 2, true", "EXPIRED, 0, true", "EXPIRED, 2, false",
            "CANCELED, 0, false", "FAILED, 0, false"})
    void 끝난_주문의_입력값만_정리한다(String status, int daysAgo, boolean remains) {
        Long orderId = createOrder(status, daysAgo);

        reportDataCleaner.deleteLeftoverInputs();

        assertThat(hasInput(orderId)).isEqualTo(remains);
    }

    @ParameterizedTest(name = "마지막 작업 {0} -> 남음 {1}")
    @CsvSource({"SUCCEEDED, false", "FAILED, true"})
    void 결제된_주문은_마지막_생성이_성공했을_때만_정리한다(String lastStatus, boolean remains) {
        Long orderId = createOrder("PAID", 0);
        createJob(orderId, "FAILED", 1);
        createJob(orderId, lastStatus, 0);

        reportDataCleaner.deleteLeftoverInputs();

        assertThat(hasInput(orderId)).isEqualTo(remains);
    }

    @Test
    void 다시_만드는_중이면_이전에_성공했어도_입력값을_남긴다() {
        Long orderId = createOrder("PAID", 0);
        createJob(orderId, "SUCCEEDED", 1);
        jdbc.update("""
                INSERT INTO generation_job (order_id, status, rule_version, prompt_version, model)
                VALUES (?, 'RUNNING', '1.0', '0.1', 'fake')
                """, orderId);

        reportDataCleaner.deleteLeftoverInputs();

        assertThat(hasInput(orderId)).isTrue();
    }

    @Test
    void 입력값을_지우면_만들다_만_묶음의_글도_지운다() {
        Long orderId = createOrder("PAID", 0);
        Long jobId = createJob(orderId, "FAILED", 0);

        reportDataCleaner.deleteInput(orderId);
        reportDataCleaner.deleteInput(orderId); // 두 번 불러도 문제없음

        assertThat(hasInput(orderId)).isFalse();
        assertThat(jdbc.queryForObject("SELECT content IS NULL FROM generation_chunk WHERE job_id = ?",
                Boolean.class, jobId)).isTrue();
    }

    @Test
    void 보관_기간이_지난_기록만_지운다() {
        Long orderId = createOrder("PAID", 0);
        Long oldJobId = createJob(orderId, "FAILED", 366);
        Long recentJobId = createJob(orderId, "FAILED", 364);

        reportDataCleaner.deleteOldLogs();

        assertThat(count("generation_job WHERE id = ?", oldJobId)).isZero();
        assertThat(count("generation_chunk WHERE job_id = ?", oldJobId)).isZero();
        assertThat(count("cost_log WHERE job_id = ?", oldJobId)).isZero();
        assertThat(count("generation_job WHERE id = ?", recentJobId)).isEqualTo(1);
        assertThat(count("cost_log WHERE job_id = ?", recentJobId)).isEqualTo(1);
    }

    private Long createOrder(String status, int daysAgo) {
        Long orderId = jdbc.queryForObject("""
                INSERT INTO purchase_order (order_no, member_id, product_code, amount, status, request_key, updated_at)
                VALUES (?, ?, 'M01', 1000, ?, ?, now() - make_interval(days => ?)) RETURNING id
                """, Long.class, randomKey(), memberId, status, randomKey(), daysAgo);
        jdbc.update("""
                INSERT INTO order_input (order_id, encrypted_input, analysis, rule_version, target_fingerprint)
                VALUES (?, 'test', '{}', '1.0', ?)
                """, orderId, "a".repeat(64));
        return orderId;
    }

    // 끝난 작업과 묶음 1개, 비용 기록 1개
    private Long createJob(Long orderId, String status, int daysAgo) {
        Long jobId = jdbc.queryForObject("""
                INSERT INTO generation_job (order_id, status, rule_version, prompt_version, model, finished_at)
                VALUES (?, ?, '1.0', '0.1', 'fake', now() - make_interval(days => ?)) RETURNING id
                """, Long.class, orderId, status, daysAgo);
        jdbc.update("""
                INSERT INTO generation_chunk (job_id, seq, status, content) VALUES (?, 1, 'SUCCEEDED', '{}')
                """, jobId);
        jdbc.update("""
                INSERT INTO cost_log (job_id, product_code, kind, model, prompt_version, created_at)
                VALUES (?, 'M01', 'GENERATE', 'fake', '0.1', now() - make_interval(days => ?))
                """, jobId, daysAgo);
        return jobId;
    }

    private boolean hasInput(Long orderId) {
        return count("order_input WHERE order_id = ?", orderId) == 1;
    }

    private Integer count(String from, Long id) {
        return jdbc.queryForObject("SELECT count(*) FROM " + from, Integer.class, id);
    }

    private String randomKey() {
        return UUID.randomUUID().toString().substring(0, 30);
    }
}
