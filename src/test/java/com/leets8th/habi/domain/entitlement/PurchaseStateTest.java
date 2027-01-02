package com.leets8th.habi.domain.entitlement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.leets8th.habi.domain.auth.service.AuthCookies;
import com.leets8th.habi.domain.auth.service.AuthService;
import com.leets8th.habi.domain.auth.service.SessionService;
import com.leets8th.habi.domain.entitlement.dto.request.OrderCheckRequest.BirthInput;
import com.leets8th.habi.domain.entitlement.enums.EntitlementSource;
import com.leets8th.habi.domain.entitlement.service.EntitlementService;
import com.leets8th.habi.domain.entitlement.service.TargetFingerprint;
import com.leets8th.habi.domain.setting.enums.SettingKey;
import com.leets8th.habi.domain.setting.service.AppSettingService;
import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.stream.LongStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

// 상품 상태, 권리 확인, 권리 발급을 실제 DB로 확인. 주문·결제·리포트는 SQL로 만들고 테스트가 끝나면 되돌림
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PurchaseStateTest {

    private static final BirthInput PARTNER = new BirthInput("1998-03-04", "SOLAR", false);

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private AuthService authService;
    @Autowired
    private SessionService sessionService;
    @Autowired
    private AppSettingService appSettingService;
    @Autowired
    private EntitlementService entitlementService;
    @Autowired
    private TargetFingerprint targetFingerprint;
    @Autowired
    private TransactionTemplate transactionTemplate;

    private Cookie session;
    private Long memberId;

    @BeforeEach
    void setUp() {
        String token = authService.loginAsTestMember("state" + UUID.randomUUID().toString().substring(0, 8));
        session = new Cookie(AuthCookies.SESSION, token);
        memberId = sessionService.authenticate(token).orElseThrow().memberId();
    }

    @Test
    void 비회원은_가격과_판매_여부만_정해진_순서로_받는다() throws Exception {
        set(SettingKey.SALES_M01, true);
        set(SettingKey.SALES_M02, false);
        mvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code").value(contains("M01", "M02", "M03", "M04")))
                .andExpect(jsonPath("$[*].price").value(contains(1000, 4900, 4900, 4900)))
                .andExpect(jsonPath("$[0].salesOpen").value(true))
                .andExpect(jsonPath("$[1].salesOpen").value(false))
                .andExpect(jsonPath("$[0].state").isEmpty());
        mvc.perform(get("/api/products/M01/state")).andExpect(jsonPath("$.mine.state").value("NONE"));
    }

    @Test
    void 설정을_바꾸면_앱_설정에_반영되고_이력이_남는다() throws Exception {
        set(SettingKey.MAINTENANCE, true);
        set(SettingKey.MAINTENANCE, false);
        set(SettingKey.SALES_M03, true);
        mvc.perform(get("/api/config"))
                .andExpect(header().string("Cache-Control", "max-age=300, public"))
                .andExpect(jsonPath("$.maintenance").value(false))
                .andExpect(jsonPath("$.salesOpen.M03").value(true));
        assertThat(jdbc.queryForObject(
                "select count(*) from app_setting_history where setting_key = 'maintenance' and changed_by = 'test'",
                Integer.class)).isEqualTo(2);
    }

    // STEP 11 05절 표시 상태 표. 주문 | 결제 | 권리 | 생성 | 리포트(NEW·VIEWED) | 결과
    @ParameterizedTest(name = "{0} {1} {2} {3} {4} -> {5}")
    @CsvSource(delimiter = '|', nullValues = "-", value = {
            "PENDING  | -                | false | -         | -      | PAY_CHECKING",
            "EXPIRED  | -                | false | -         | -      | NONE",
            "FAILED   | FAILED           | false | -         | -      | NONE",
            "CANCELED | -                | false | -         | -      | NONE",
            "CANCELED | CANCELED         | false | -         | -      | REFUNDED",
            "HOLD     | AMOUNT_MISMATCH  | false | -         | -      | PAY_HOLD",
            "HOLD     | CANCEL_REQUESTED | false | -         | -      | PAY_HOLD",
            "PAID     | CANCEL_REQUESTED | true  | -         | VIEWED | PAY_HOLD",
            "PAID     | APPROVED         | true  | -         | -      | MAKING",
            "PAID     | -                | true  | RUNNING   | -      | MAKING",
            "PAID     | APPROVED         | true  | FAILED    | -      | RECOVERING",
            "PAID     | APPROVED         | true  | SUCCEEDED | NEW    | READY_NEW",
            "PAID     | APPROVED         | true  | SUCCEEDED | VIEWED | READY"
    })
    void 주문과_결제와_생성_상태를_표시_상태_하나로_합친다(
            String order, String payment, boolean entitled, String job, String report, String expected)
            throws Exception {
        long orderId = order("M02", order);
        if (payment != null) {
            payment(orderId, payment);
        }
        if (entitled) {
            entitlementService.issue(orderId, EntitlementSource.PAID);
        }
        if (job != null) {
            job(orderId, job, false);
        }
        if (report != null) {
            report(orderId, "other");
            if (report.equals("VIEWED")) {
                jdbc.update("update purchase_order set first_viewed_at = now() where id = ?", orderId);
            }
        }
        state("M02").andExpect(jsonPath("$.mine.state").value(expected))
                .andExpect(jsonPath("$.mine.paymentExpired").value(order.equals("EXPIRED")));
    }

    @Test
    void 이중_결제를_취소하는_동안에도_산_리포트는_볼_수_있다() throws Exception {
        long orderId = paidWithReport("M02", "x");
        payment(orderId, "CANCEL_REQUESTED");
        state("M02").andExpect(jsonPath("$.mine.state").value("READY_NEW"))
                .andExpect(jsonPath("$.mine.reportId").isNotEmpty());
    }

    @Test
    void 비용_상한으로_실패하면_다시_시도할_수_없다() throws Exception {
        long orderId = paid("M02");
        job(orderId, "FAILED", false);
        state("M02").andExpect(jsonPath("$.mine.retryable").value(true));
        job(orderId, "FAILED", true);
        state("M02").andExpect(jsonPath("$.mine.retryable").value(false));
    }

    @Test
    void 새_주문이_미결제로_끝나도_전에_산_리포트가_보인다() throws Exception {
        paidWithReport("M03", "x");
        order("M03", "EXPIRED");
        state("M03").andExpect(jsonPath("$.mine.state").value("READY_NEW"));
    }

    @Test
    void 한_번만_살_수_있는_상품은_이미_샀으면_막는다() throws Exception {
        set(SettingKey.SALES_M01, true);
        check("M01", null).andExpect(jsonPath("$.result").value("OK"));
        paid("M01");
        check("M01", null).andExpect(jsonPath("$.result").value("ALREADY_OWNED"))
                .andExpect(jsonPath("$.existing.orderNo").isNotEmpty());
    }

    @Test
    void 연애_상품은_같은_상대가_완성됐으면_안내하고_만드는_중이면_막는다() throws Exception {
        set(SettingKey.SALES_M03, true);
        String fingerprint = targetFingerprint.of(memberId, PARTNER);
        long making = paid("M03");
        jdbc.update("""
                insert into order_input (order_id, encrypted_input, analysis, rule_version, target_fingerprint)
                values (?, 'x', '{}', 'v1', ?)
                """, making, fingerprint);
        check("M03", "1998-03-04").andExpect(jsonPath("$.result").value("ORDER_PENDING"));
        check("M03", "1997-01-01").andExpect(jsonPath("$.result").value("OK"));

        jdbc.update("delete from order_input where order_id = ?", making);
        report(making, fingerprint);
        check("M03", "1998-03-04").andExpect(jsonPath("$.result").value("SIMILAR_OWNED"));
    }

    @Test
    void 결제_확인_중인_주문이_있으면_막는다() throws Exception {
        set(SettingKey.SALES_M03, true);
        order("M03", "PENDING");
        check("M03", "1997-01-01").andExpect(jsonPath("$.result").value("ORDER_PENDING"));
    }

    @Test
    void 판매가_꺼져도_이용권은_쓸_수_있다() throws Exception {
        set(SettingKey.SALES_M01, false);
        set(SettingKey.VOUCHER, true);
        check("M01", null).andExpect(jsonPath("$.result").value("SALES_CLOSED"));
        UUID voucherId = entitlementService.grantVoucher(memberId);
        entityManager.flush();
        check("M01", null).andExpect(jsonPath("$.result").value("REWARD_AVAILABLE"))
                .andExpect(jsonPath("$.voucherId").value(voucherId.toString()));
        state("M01").andExpect(jsonPath("$.mine.state").value("REWARD_UNUSED"));
        state("M02").andExpect(jsonPath("$.mine.state").value("NONE"));
    }

    @Test
    void 잘못된_요청은_거절한다() throws Exception {
        check("M03", null).andExpect(status().isBadRequest());
        check("M03", "19980304").andExpect(status().isBadRequest());
        check("M03", "2001-02-29").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_DATE"));
        check("M03", "1949-12-31").andExpect(jsonPath("$.code").value("OUT_OF_RANGE"));
        mvc.perform(post("/api/orders/check").contentType(MediaType.APPLICATION_JSON)
                .content("{\"productCode\":\"M01\"}")).andExpect(status().isUnauthorized());
    }

    @Test
    void 지문은_회원마다_다르고_원본을_담지_않는다() {
        String fingerprint = targetFingerprint.of(memberId, PARTNER);
        assertThat(fingerprint).hasSize(64).doesNotContain("1998").isEqualTo(targetFingerprint.of(memberId, PARTNER));
        assertThat(targetFingerprint.of(memberId + 1, PARTNER)).isNotEqualTo(fingerprint);
        // 양력 1998-03-04 = 음력 1998-02-06
        assertThat(targetFingerprint.of(memberId, new BirthInput("1998-02-06", "LUNAR", false))).isEqualTo(fingerprint);
    }

    @Test
    void 권리는_주문당_하나이고_다른_주문으로_가진_상품은_발급하지_않는다() {
        long first = order("M01", "PAID");
        long second = order("M01", "PAID");
        assertThat(entitlementService.issue(first, EntitlementSource.PAID)).isTrue();
        assertThat(entitlementService.issue(first, EntitlementSource.PAID)).isTrue();
        assertThat(entitlementService.issue(second, EntitlementSource.VOUCHER)).isFalse();

        // 환불한 뒤에는 다시 살 수 있지만, 늦게 온 중복 통지가 환불한 권리를 되살리지는 않음
        entitlementService.revoke(first);
        assertThat(entitlementService.issue(first, EntitlementSource.PAID)).isFalse();
        assertThat(entitlementService.issue(second, EntitlementSource.VOUCHER)).isTrue();
    }

    @Test
    void 이용권은_한_번만_쓰고_실패하면_되돌려_받아_다시_쓴다() {
        UUID voucherId = entitlementService.grantVoucher(memberId);
        long first = order("M01", "PAID");
        long second = order("M01", "PAID");
        assertThat(entitlementService.useVoucher(voucherId, memberId + 1, first)).isFalse();
        assertThat(entitlementService.useVoucher(voucherId, memberId, first)).isTrue();
        assertThat(entitlementService.useVoucher(voucherId, memberId, second)).isFalse();
        assertThat(entitlementService.issue(first, EntitlementSource.VOUCHER)).isTrue();

        entitlementService.restoreVoucher(first);
        assertThat(entitlementService.useVoucher(voucherId, memberId, second)).isTrue();
        assertThat(entitlementService.issue(second, EntitlementSource.VOUCHER)).isTrue();
        assertThat(entitlementService.revokeUnusedVouchers(memberId)).isZero();
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void 결제와_이용권이_동시에_확정돼도_권리는_하나다() throws Exception {
        try {
            long[] orders = LongStream.range(0, 6).map(i -> order("M01", "PAID")).toArray();
            assertThatThrownBy(() -> entitlementService.issue(orders[0], EntitlementSource.PAID))
                    .isInstanceOf(IllegalTransactionStateException.class);

            CyclicBarrier barrier = new CyclicBarrier(orders.length);
            long issued = 0;
            try (var executor = Executors.newFixedThreadPool(orders.length)) {
                var futures = executor.invokeAll(LongStream.of(orders).mapToObj(id -> (Callable<Boolean>) () -> {
                    barrier.await();
                    return transactionTemplate.execute(
                            status -> entitlementService.issue(id, EntitlementSource.PAID));
                }).toList());
                for (var future : futures) {
                    issued += future.get() ? 1 : 0;
                }
            }
            assertThat(issued).isEqualTo(1);
        } finally {
            for (String table : new String[] {"entitlement", "purchase_order", "login_session", "consent"}) {
                jdbc.update("delete from " + table + " where member_id = ?", memberId);
            }
            jdbc.update("delete from member where id = ?", memberId);
        }
    }

    private void set(SettingKey key, boolean enabled) {
        appSettingService.change(key, enabled, "test");
    }

    private ResultActions state(String productCode) throws Exception {
        return mvc.perform(get("/api/products/" + productCode + "/state").cookie(session))
                .andExpect(status().isOk());
    }

    private ResultActions check(String productCode, String partnerBirthDate) throws Exception {
        String partner = partnerBirthDate == null ? "null"
                : "{\"birthDate\":\"" + partnerBirthDate + "\",\"calendarType\":\"SOLAR\",\"leapMonth\":false}";
        return mvc.perform(post("/api/orders/check").cookie(session).contentType(MediaType.APPLICATION_JSON)
                .content("{\"productCode\":\"" + productCode + "\",\"partner\":" + partner + "}"));
    }

    private long order(String productCode, String status) {
        return jdbc.queryForObject("""
                insert into purchase_order (order_no, member_id, product_code, amount, status, request_key)
                values (?, ?, ?, 1000, ?, ?) returning id
                """, Long.class, UUID.randomUUID().toString(), memberId, productCode, status,
                UUID.randomUUID().toString());
    }

    private void payment(long orderId, String status) {
        jdbc.update("insert into payment (order_id, amount, status) values (?, 1000, ?)", orderId, status);
    }

    private long paid(String productCode) {
        long orderId = order(productCode, "PAID");
        payment(orderId, "APPROVED");
        entitlementService.issue(orderId, EntitlementSource.PAID);
        return orderId;
    }

    private long paidWithReport(String productCode, String fingerprint) {
        long orderId = paid(productCode);
        report(orderId, fingerprint);
        return orderId;
    }

    private void job(long orderId, String status, boolean costCapHit) {
        jdbc.update("""
                insert into generation_job
                    (order_id, status, cost_cap_hit, rule_version, prompt_version, model, finished_at)
                values (?, ?, ?, 'v1', 'v1', 'mock', case when ? in ('SUCCEEDED','FAILED') then now() end)
                """, orderId, status, costCapHit, status);
    }

    private void report(long orderId, String fingerprint) {
        jdbc.update("insert into report (order_id, content, target_fingerprint) values (?, '{}', ?)",
                orderId, fingerprint);
    }
}
