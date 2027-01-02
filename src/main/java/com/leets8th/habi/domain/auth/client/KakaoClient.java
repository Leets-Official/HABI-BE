package com.leets8th.habi.domain.auth.client;

import com.leets8th.habi.domain.auth.config.KakaoProperties;
import com.leets8th.habi.global.error.ErrorStatus;
import com.leets8th.habi.global.error.GeneralException;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

// 카카오에서 회원번호만 확인. 이름·이메일은 요청하지 않고, 받은 토큰도 저장하지 않음 (AUTH-01)
@Slf4j
@Component
public class KakaoClient {

    private static final String AUTHORIZE_URL = "https://kauth.kakao.com/oauth/authorize";
    private static final String TOKEN_URL = "https://kauth.kakao.com/oauth/token";
    private static final String TOKEN_INFO_URL = "https://kapi.kakao.com/v1/user/access_token_info";
    private static final Pattern ERROR_CODE = Pattern.compile("KOE\\d+");

    private final KakaoProperties properties;
    private final RestClient restClient;

    @Autowired
    public KakaoClient(KakaoProperties properties) {
        this(properties, RestClient.builder().requestFactory(requestFactory()));
    }

    KakaoClient(KakaoProperties properties, RestClient.Builder builder) {
        this.properties = properties;
        this.restClient = builder.build();
    }

    // 카카오가 느려도 우리 서버의 요청 스레드가 오래 묶이지 않게 함
    private static JdkClientHttpRequestFactory requestFactory() {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(5));
        return factory;
    }

    public String createAuthorizeUrl(String state) {
        if (properties.clientId().isBlank()) {
            log.error("KAKAO_CLIENT_ID is not set");
            throw new GeneralException(ErrorStatus.KAKAO_UNAVAILABLE);
        }
        return UriComponentsBuilder.fromUriString(AUTHORIZE_URL)
                .queryParam("response_type", "code")
                .queryParam("client_id", "{clientId}")
                .queryParam("redirect_uri", "{redirectUri}")
                .queryParam("state", "{state}")
                .encode()
                .buildAndExpand(properties.clientId(), properties.redirectUri(), state)
                .toUriString();
    }

    public String fetchKakaoId(String code) {
        try {
            String accessToken = fetchAccessToken(code);
            TokenInfoResponse info = restClient.get()
                    .uri(TOKEN_INFO_URL)
                    .headers(headers -> headers.setBearerAuth(accessToken))
                    .retrieve()
                    .body(TokenInfoResponse.class);
            if (info == null || info.id() == null) {
                throw new GeneralException(ErrorStatus.KAKAO_UNAVAILABLE);
            }
            return info.id().toString();
        } catch (HttpClientErrorException.BadRequest e) {
            // 만료됐거나 이미 사용한 인가 코드. 사용자가 다시 로그인하면 해결됨
            log.warn("Kakao rejected the login request: {}", errorCode(e));
            throw new GeneralException(ErrorStatus.KAKAO_LOGIN_FAILED);
        } catch (RestClientException e) {
            // 카카오 장애, 시간 초과, 잘못된 앱 키. 다시 로그인해도 해결되지 않음
            log.error("Kakao login is unavailable: {}", e.getClass().getSimpleName());
            throw new GeneralException(ErrorStatus.KAKAO_UNAVAILABLE);
        }
    }

    // 응답 본문에는 인가 코드가 섞여 있을 수 있어 오류 코드(예: KOE320)만 로그에 남김
    private String errorCode(HttpClientErrorException e) {
        Matcher matcher = ERROR_CODE.matcher(e.getResponseBodyAsString());
        return matcher.find() ? matcher.group() : "unknown";
    }

    private String fetchAccessToken(String code) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", properties.clientId());
        form.add("redirect_uri", properties.redirectUri());
        form.add("code", code);
        if (!properties.clientSecret().isBlank()) {
            form.add("client_secret", properties.clientSecret());
        }
        TokenResponse token = restClient.post()
                .uri(TOKEN_URL)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(TokenResponse.class);
        if (token == null || token.accessToken() == null) {
            throw new GeneralException(ErrorStatus.KAKAO_UNAVAILABLE);
        }
        return token.accessToken();
    }

    record TokenResponse(@JsonProperty("access_token") String accessToken) {
    }

    record TokenInfoResponse(Long id) {
    }
}
