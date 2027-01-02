package com.leets8th.habi.domain.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.leets8th.habi.domain.auth.client.KakaoClient;
import com.leets8th.habi.domain.auth.service.AuthCookies;
import com.leets8th.habi.domain.auth.service.AuthCleanupJob;
import com.leets8th.habi.domain.auth.service.AuthService;
import com.leets8th.habi.global.security.LoginMember;
import com.leets8th.habi.global.security.TokenGenerator;
import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

// 로그인 시작부터 로그아웃까지 실제 DB로 확인. 카카오만 가짜이고, 테스트가 끝나면 데이터는 되돌림
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Import(AuthFlowTest.WhoAmIController.class)
@Transactional
class AuthFlowTest {

    private static final String KAKAO_ID = "flow-test-1";
    private static final String DRAFT = """
            {"returnDraft":{"purpose":"ORDER","productCode":"M03","step":"CONFIRM",
             "selfInput":{"nickname":"건우","birthDate":"1999-01-02","calendarType":"SOLAR","leapMonth":false},
             "partnerBirthDate":"1998-03-04"}}
            """;

    @RestController
    static class WhoAmIController {

        @GetMapping("/test/me")
        String me(@LoginMember Long memberId) {
            return String.valueOf(memberId);
        }

        @GetMapping("/api/auth/test/optional")
        String optional(@LoginMember Long memberId) {
            return String.valueOf(memberId);
        }
    }

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private AuthService authService;
    @Autowired
    private AuthCleanupJob cleanupJob;
    @MockitoBean
    private KakaoClient kakaoClient;

    @BeforeEach
    void setUp() {
        given(kakaoClient.createAuthorizeUrl(anyString())).willReturn("https://kakao.test");
        given(kakaoClient.fetchKakaoId(anyString())).willReturn(KAKAO_ID);
    }

    @Test
    void 신규_회원은_약관에_동의한_뒤에_만들어지고_하던_일을_이어간다() throws Exception {
        MockHttpServletResponse completed = complete(start(DRAFT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isNewMember").value(true))
                .andExpect(jsonPath("$.returnDraft").isEmpty())
                .andExpect(cookie().doesNotExist(AuthCookies.SESSION))
                .andReturn().getResponse();
        assertThat(memberCount()).isZero();
        Cookie signup = completed.getCookie(AuthCookies.SIGNUP);

        // 약관에 동의하지 않으면 거절하고, 가입 대기 상태는 그대로 남아 다시 시도할 수 있음
        signup(signup, false).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TERMS_REQUIRED"));
        mvc.perform(post("/api/auth/signup").cookie(signup).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(jsonPath("$.code").value("TERMS_REQUIRED"));
        assertThat(memberCount()).isZero();

        Cookie session = signup(signup, true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.returnDraft.productCode").value("M03"))
                .andExpect(jsonPath("$.returnDraft.selfInput.birthDate").value("1999-01-02"))
                .andExpect(content().string(not(containsString("1998-03-04"))))
                .andReturn().getResponse().getCookie(AuthCookies.SESSION);
        assertThat(memberCount()).isEqualTo(1);
        assertThat(count("consent c join member m on m.id = c.member_id where m.kakao_id = '" + KAKAO_ID + "'"))
                .isEqualTo(2);
        assertThat(count("visitor_link where visitor_id = 'visitor-1'")).isEqualTo(1);
        mvc.perform(get("/test/me").cookie(session)).andExpect(status().isOk());

        // 가입 대기 상태는 1회용
        signup(signup, true).andExpect(status().isUnauthorized());
    }

    @Test
    void 기존_회원은_바로_로그인되고_하던_일을_받는다() throws Exception {
        join();
        complete(start(DRAFT))
                .andExpect(jsonPath("$.isNewMember").value(false))
                .andExpect(jsonPath("$.returnDraft.purpose").value("ORDER"))
                .andExpect(jsonPath("$.returnDraftExpired").value(false))
                .andExpect(cookie().httpOnly(AuthCookies.SESSION, true))
                .andExpect(cookie().secure(AuthCookies.SESSION, true))
                .andExpect(cookie().attribute(AuthCookies.SESSION, "SameSite", "Lax"))
                .andExpect(cookie().maxAge(AuthCookies.SESSION, 30 * 24 * 60 * 60));
    }

    @Test
    void 초안이_만료돼_지워져도_로그인은_되고_이어갈_수_없다고_알린다() throws Exception {
        join();
        Cookie state = start(DRAFT);
        jdbc.update("update auth_draft set expires_at = now() - interval '1 minute' where token_hash = ?",
                TokenGenerator.hash(state.getValue()));
        entityManager.clear();
        cleanupJob.deleteExpired();
        assertThat(count("auth_draft where token_hash = '" + TokenGenerator.hash(state.getValue()) + "'")).isZero();

        complete(state)
                .andExpect(jsonPath("$.isNewMember").value(false))
                .andExpect(jsonPath("$.returnDraft").isEmpty())
                .andExpect(jsonPath("$.returnDraftExpired").value(true));
    }

    @Test
    void 하던_일이_없으면_만료로_알리지_않는다() throws Exception {
        join();
        complete(start("{}")).andExpect(jsonPath("$.returnDraftExpired").value(false));
    }

    @Test
    void 양력에_없는_음력_날짜도_초안에_담을_수_있다() throws Exception {
        start("""
                {"returnDraft":{"purpose":"ORDER","selfInput":{"birthDate":"1990-02-30","calendarType":"LUNAR"}}}
                """);
    }

    @Test
    void 초안은_암호화해서_저장한다() throws Exception {
        Cookie state = start(DRAFT);
        String stored = jdbc.queryForObject("select payload_encrypted from auth_draft where token_hash = ?",
                String.class, TokenGenerator.hash(state.getValue()));
        assertThat(stored).doesNotContain("1999-01-02");
    }

    @Test
    void 로그인을_시작한_브라우저가_아니면_거절한다() throws Exception {
        mvc.perform(post("/api/auth/kakao/complete").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"c\",\"state\":\"attacker\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("KAKAO_LOGIN_FAILED"));
    }

    @Test
    void 로그아웃하면_같은_쿠키를_다시_쓸_수_없다() throws Exception {
        Cookie session = join();
        mvc.perform(post("/api/auth/logout").cookie(session))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge(AuthCookies.SESSION, 0));
        mvc.perform(get("/test/me").cookie(session))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));
        mvc.perform(post("/api/auth/logout")).andExpect(status().isNoContent());
    }

    @Test
    void 만료된_세션과_탈퇴한_회원은_로그인이_풀린다() throws Exception {
        Cookie session = join();
        jdbc.update("update login_session set expires_at = now() where token_hash = ?", hash(session));
        entityManager.clear();
        mvc.perform(get("/test/me").cookie(session)).andExpect(status().isUnauthorized());

        Cookie another = complete(start("{}")).andReturn().getResponse().getCookie(AuthCookies.SESSION);
        mvc.perform(get("/test/me").cookie(another)).andExpect(status().isOk());
        jdbc.update("update member set withdrawn_at = now() where kakao_id = ?", KAKAO_ID);
        mvc.perform(get("/test/me").cookie(another)).andExpect(status().isUnauthorized());
    }

    @Test
    void 세션은_하루에_한_번만_연장한다() throws Exception {
        Cookie session = join();
        mvc.perform(get("/test/me").cookie(session)).andExpect(header().doesNotExist("Set-Cookie"));

        jdbc.update("update login_session set expires_at = now() + interval '10 days' where token_hash = ?",
                hash(session));
        entityManager.clear();
        mvc.perform(get("/test/me").cookie(session))
                .andExpect(cookie().value(AuthCookies.SESSION, session.getValue()));
        entityManager.flush();
        assertThat(count("login_session where token_hash = '" + hash(session)
                + "' and expires_at > now() + interval '29 days'")).isEqualTo(1);
    }

    @Test
    void 열어_둔_API는_비회원이면_null_회원이면_id를_받는다() throws Exception {
        mvc.perform(get("/api/auth/test/optional")).andExpect(content().string("null"));
        Cookie session = join();
        mvc.perform(get("/api/auth/test/optional").cookie(session)).andExpect(content().string(whoAmI(session)));
    }

    @Test
    void 개발용_로그인은_같은_이름이면_같은_회원이다() throws Exception {
        String first = whoAmI(devLogin());
        assertThat(whoAmI(devLogin())).isEqualTo(first);
        assertThat(count("member where kakao_id = 'test-flow' and test_account")).isEqualTo(1);
    }

    // 테스트의 트랜잭션이 서비스에 빠진 트랜잭션을 가리지 않도록 실제 요청처럼 트랜잭션 없이 확인
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void 트랜잭션_없이_요청해도_기존_회원이_로그인되고_방문자가_연결된다() throws Exception {
        String member = "(select id from member where kakao_id = '" + KAKAO_ID + "')";
        try {
            join();
            jdbc.update("delete from visitor_link where member_id in " + member);

            complete(start(DRAFT))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.isNewMember").value(false))
                    .andExpect(jsonPath("$.returnDraft.purpose").value("ORDER"))
                    .andExpect(cookie().exists(AuthCookies.SESSION));
            assertThat(count("visitor_link where visitor_id = 'visitor-1' and member_id in " + member)).isEqualTo(1);
        } finally {
            jdbc.update("delete from visitor_link where member_id in " + member);
            jdbc.update("delete from login_session where member_id in " + member);
            jdbc.update("delete from consent where member_id in " + member);
            jdbc.update("delete from member where kakao_id = '" + KAKAO_ID + "'");
        }
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void 동시에_가입해도_회원은_한_명이다() throws Exception {
        int requests = 8;
        CyclicBarrier barrier = new CyclicBarrier(requests);
        try (var executor = Executors.newFixedThreadPool(requests)) {
            Callable<String> signup = () -> {
                barrier.await();
                return authService.loginAsTestMember("race");
            };
            var futures = executor.invokeAll(IntStream.range(0, requests).mapToObj(i -> signup).toList());
            for (var future : futures) {
                assertThat(future.get()).isNotBlank();
            }
            assertThat(count("member where kakao_id = 'test-race'")).isEqualTo(1);
            assertThat(count("consent c join member m on m.id = c.member_id where m.kakao_id = 'test-race'"))
                    .isEqualTo(2);
        } finally {
            String member = "(select id from member where kakao_id = 'test-race')";
            jdbc.update("delete from login_session where member_id in " + member);
            jdbc.update("delete from consent where member_id in " + member);
            jdbc.update("delete from member where kakao_id = 'test-race'");
        }
    }

    private Cookie start(String body) throws Exception {
        return mvc.perform(post("/api/auth/kakao/start").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authorizeUrl").value("https://kakao.test"))
                .andReturn().getResponse().getCookie(AuthCookies.LOGIN_STATE);
    }

    private ResultActions complete(Cookie state) throws Exception {
        return mvc.perform(post("/api/auth/kakao/complete").cookie(state).contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"c\",\"state\":\"" + state.getValue() + "\",\"visitorId\":\"visitor-1\"}"));
    }

    private ResultActions signup(Cookie signup, boolean agreed) throws Exception {
        return mvc.perform(post("/api/auth/signup").cookie(signup).contentType(MediaType.APPLICATION_JSON)
                .content("{\"termsAgreed\":" + agreed + ",\"ageConfirmed\":true}"));
    }

    private Cookie join() throws Exception {
        Cookie signup = complete(start("{}")).andReturn().getResponse().getCookie(AuthCookies.SIGNUP);
        return signup(signup, true).andReturn().getResponse().getCookie(AuthCookies.SESSION);
    }

    private Cookie devLogin() throws Exception {
        return mvc.perform(post("/api/dev/login").param("name", "flow"))
                .andExpect(status().isNoContent())
                .andReturn().getResponse().getCookie(AuthCookies.SESSION);
    }

    private String whoAmI(Cookie session) throws Exception {
        return mvc.perform(get("/test/me").cookie(session)).andReturn().getResponse().getContentAsString();
    }

    private String hash(Cookie cookie) {
        return TokenGenerator.hash(cookie.getValue());
    }

    private int memberCount() {
        return count("member where kakao_id = '" + KAKAO_ID + "'");
    }

    private int count(String from) {
        return jdbc.queryForObject("select count(*) from " + from, Integer.class);
    }
}
