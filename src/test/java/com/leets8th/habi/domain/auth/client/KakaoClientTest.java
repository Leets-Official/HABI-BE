package com.leets8th.habi.domain.auth.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.leets8th.habi.domain.auth.config.KakaoProperties;
import com.leets8th.habi.global.error.ErrorStatus;
import com.leets8th.habi.global.error.GeneralException;
import java.io.IOException;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;

// 카카오 서버 대신 가짜 응답으로 요청 형식과 오류 구분을 확인
class KakaoClientTest {

    private static final String TOKEN_URL = "https://kauth.kakao.com/oauth/token";
    private static final String TOKEN_INFO_URL = "https://kapi.kakao.com/v1/user/access_token_info";

    private MockRestServiceServer kakao;
    private KakaoClient kakaoClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        kakao = MockRestServiceServer.bindTo(builder).build();
        kakaoClient = new KakaoClient(
                new KakaoProperties("test-client", "test-secret", "http://localhost:5173/auth/callback"), builder);
    }

    @Test
    void 이동_주소의_값은_인코딩되고_추가_동의를_요청하지_않는다() {
        assertThat(kakaoClient.createAuthorizeUrl("abc.d")).isEqualTo(
                "https://kauth.kakao.com/oauth/authorize?response_type=code&client_id=test-client"
                        + "&redirect_uri=http%3A%2F%2Flocalhost%3A5173%2Fauth%2Fcallback&state=abc.d");
    }

    @Test
    void 인가_코드로_회원번호를_가져온다() {
        kakao.expect(requestTo(TOKEN_URL))
                .andExpect(content().formDataContains(Map.of(
                        "grant_type", "authorization_code", "code", "code-1", "client_secret", "test-secret")))
                .andRespond(withSuccess("{\"access_token\":\"token-1\"}", MediaType.APPLICATION_JSON));
        kakao.expect(requestTo(TOKEN_INFO_URL))
                .andExpect(header("Authorization", "Bearer token-1"))
                .andRespond(withSuccess("{\"id\":4123456789,\"expires_in\":100,\"app_id\":1}",
                        MediaType.APPLICATION_JSON));

        assertThat(kakaoClient.fetchKakaoId("code-1")).isEqualTo("4123456789");
        kakao.verify();
    }

    @Test
    void 잘못된_인가_코드는_다시_로그인으로_안내한다() {
        expectError(withStatus(HttpStatus.BAD_REQUEST).body("{\"error_code\":\"KOE320\"}"),
                ErrorStatus.KAKAO_LOGIN_FAILED);
    }

    @Test
    void 카카오_장애는_로그인_실패와_구분한다() {
        expectError(withStatus(HttpStatus.BAD_GATEWAY), ErrorStatus.KAKAO_UNAVAILABLE);
    }

    @Test
    void 잘못된_앱_키는_사용자_잘못이_아니다() {
        expectError(withStatus(HttpStatus.UNAUTHORIZED), ErrorStatus.KAKAO_UNAVAILABLE);
    }

    @Test
    void 연결이_끊기면_카카오_장애로_본다() {
        expectError(withException(new IOException("timeout")), ErrorStatus.KAKAO_UNAVAILABLE);
    }

    private void expectError(ResponseCreator response, ErrorStatus expected) {
        kakao.expect(requestTo(TOKEN_URL)).andRespond(response);
        assertThatThrownBy(() -> kakaoClient.fetchKakaoId("code-1"))
                .isInstanceOfSatisfying(GeneralException.class,
                        e -> assertThat(e.getErrorStatus()).isEqualTo(expected));
    }
}
