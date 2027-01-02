package com.leets8th.habi.domain.auth.service;

import com.leets8th.habi.domain.auth.config.AuthProperties;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

// Domain을 지정하지 않아 API 주소에만 전송되는 쿠키. 자바스크립트에서 읽을 수 없음(HttpOnly)
@Component
@RequiredArgsConstructor
public class AuthCookies {

    public static final String SESSION = "HABI_SESSION";
    public static final String LOGIN_STATE = "HABI_LOGIN_STATE";
    public static final String SIGNUP = "HABI_SIGNUP";

    private static final String AUTH_PATH = "/api/auth";
    private static final Duration LOGIN_STATE_LIFETIME = Duration.ofHours(1);

    private final AuthProperties authProperties;

    public void addSession(HttpServletResponse response, String token) {
        add(response, SESSION, token, "/", SessionService.LIFETIME);
    }

    public void addLoginState(HttpServletResponse response, String state) {
        add(response, LOGIN_STATE, state, AUTH_PATH, LOGIN_STATE_LIFETIME);
    }

    public void addSignup(HttpServletResponse response, String token, Duration lifetime) {
        add(response, SIGNUP, token, AUTH_PATH, lifetime);
    }

    public void removeSession(HttpServletResponse response) {
        add(response, SESSION, "", "/", Duration.ZERO);
    }

    public void removeLoginState(HttpServletResponse response) {
        add(response, LOGIN_STATE, "", AUTH_PATH, Duration.ZERO);
    }

    public void removeSignup(HttpServletResponse response) {
        add(response, SIGNUP, "", AUTH_PATH, Duration.ZERO);
    }

    private void add(HttpServletResponse response, String name, String value, String path, Duration maxAge) {
        response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(authProperties.cookieSecure())
                .sameSite("Lax")
                .path(path)
                .maxAge(maxAge)
                .build()
                .toString());
    }
}
