package com.leets8th.habi.global.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.leets8th.habi.domain.auth.service.AuthCookies;
import com.leets8th.habi.domain.auth.service.SessionService;
import com.leets8th.habi.global.health.HealthController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

// SecurityConfig의 주소 허용·차단, CSRF, CORS 설정이 의도대로 동작하는지 확인 (DB 없이 웹 계층만 실행)
@WebMvcTest(controllers = HealthController.class)
@Import(SecurityConfig.class)
class SecurityConfigTest {

    private static final String FRONT_ORIGIN = "http://localhost:5173";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private SessionService sessionService;

    @MockitoBean
    private AuthCookies authCookies;

    @Test
    void 헬스체크는_로그인_없이_열려_있다() throws Exception {
        mvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"status\":\"ok\"}", JsonCompareMode.STRICT));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"/swagger-ui/index.html", "/v3/api-docs"})
    void Swagger_주소는_보안에_막히지_않는다(String url) throws Exception {
        // 이 테스트 환경에는 Swagger가 없어서 404가 나오지만, 보안에 막히면 401이 나온다
        int status = mvc.perform(get(url)).andReturn().getResponse().getStatus();
        assertThat(status).isNotIn(401, 403);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"/api/auth/kakao/start", "/api/dev/login"})
    void 로그인_없이_쓰는_주소는_보안에_막히지_않는다(String url) throws Exception {
        int status = mvc.perform(get(url)).andReturn().getResponse().getStatus();
        assertThat(status).isNotIn(401, 403);
    }

    @Test
    void 미래_결산은_로그인_없이_열려_있다() throws Exception {
        // 이 테스트에는 CalcController가 없어서 404가 나오지만, 보안에 막히면 401이 나온다
        int status = mvc.perform(post("/api/calc/f01")).andReturn().getResponse().getStatus();
        assertThat(status).isNotIn(401, 403);
    }

    @Test
    void 열어_두지_않은_주소는_로그인이_필요하다() throws Exception {
        mvc.perform(get("/api/members/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(
                        "{\"code\":\"AUTH_REQUIRED\",\"message\":\"로그인이 필요합니다.\"}", JsonCompareMode.STRICT));
    }

    @Test
    @WithMockUser
    void CSRF가_꺼져_있어_POST가_막히지_않는다() throws Exception {
        // 로그인한 사용자로 CSRF 토큰 없이 POST. CSRF가 켜져 있으면 403, 꺼져 있으면 403이 아님
        // (열어 둔 주소 목록과 상관없이 CSRF만 확인하기 위해 로그인 상태를 사용)
        int status = mvc.perform(post("/api/members/me")).andReturn().getResponse().getStatus();
        assertThat(status).isNotEqualTo(403);
    }

    @Test
    void 허용한_프론트_주소의_CORS_요청은_통과한다() throws Exception {
        mvc.perform(options("/health")
                        .header("Origin", FRONT_ORIGIN)
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", FRONT_ORIGIN))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"POST", "PUT", "PATCH", "DELETE"})
    void 허용한_프론트_주소는_GET_외의_메서드와_요청_헤더도_허용된다(String method) throws Exception {
        mvc.perform(options("/health")
                        .header("Origin", FRONT_ORIGIN)
                        .header("Access-Control-Request-Method", method)
                        .header("Access-Control-Request-Headers", "Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", FRONT_ORIGIN));
    }

    @Test
    void 허용하지_않은_주소의_CORS_요청은_거부된다() throws Exception {
        mvc.perform(options("/health")
                        .header("Origin", "https://unknown.example.com")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    @WithMockUser
    void 허용하지_않은_주소에서_보낸_변경_요청은_로그인해도_막힌다() throws Exception {
        mvc.perform(post("/api/members/me").header("Origin", "https://unknown.example.com"))
                .andExpect(status().isForbidden());
    }
}
