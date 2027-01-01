package com.leets8th.habi.domain.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("habi.auth")
public record AuthProperties(boolean cookieSecure, String termsVersion) {
}
