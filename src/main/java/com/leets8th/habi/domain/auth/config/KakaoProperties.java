package com.leets8th.habi.domain.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("habi.kakao")
public record KakaoProperties(String clientId, String clientSecret, String redirectUri) {

    // 실수로 로그에 찍혀도 시크릿이 보이지 않게 함
    @Override
    public String toString() {
        return "KakaoProperties[redirectUri=" + redirectUri + "]";
    }
}
