package com.leets8th.habi.domain.auth.controller;

import com.leets8th.habi.domain.auth.dto.request.KakaoCompleteRequest;
import com.leets8th.habi.domain.auth.dto.request.KakaoStartRequest;
import com.leets8th.habi.domain.auth.dto.request.SignupRequest;
import com.leets8th.habi.domain.auth.dto.response.KakaoCompleteResponse;
import com.leets8th.habi.domain.auth.dto.response.KakaoStartResponse;
import com.leets8th.habi.domain.auth.dto.response.SignupResponse;
import com.leets8th.habi.domain.auth.enums.DraftKind;
import com.leets8th.habi.domain.auth.service.AuthCookies;
import com.leets8th.habi.domain.auth.service.AuthService;
import com.leets8th.habi.domain.auth.service.AuthService.LoginResult;
import com.leets8th.habi.domain.auth.service.AuthService.LoginStart;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "인증")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final AuthCookies authCookies;

    @Operation(summary = "카카오 로그인 시작", description = "하던 일을 보관하고, 이동할 카카오 주소를 돌려줌")
    @PostMapping("/kakao/start")
    public KakaoStartResponse start(@Valid @RequestBody KakaoStartRequest request, HttpServletResponse response) {
        LoginStart start = authService.start(request.returnDraft());
        authCookies.addLoginState(response, start.state());
        return new KakaoStartResponse(start.authorizeUrl());
    }

    @Operation(summary = "카카오 로그인 완료", description = "기존 회원이면 로그인하고, 신규면 isNewMember가 true. 이때는 약관 화면으로 이동")
    @PostMapping("/kakao/complete")
    public KakaoCompleteResponse complete(
            @Valid @RequestBody KakaoCompleteRequest request,
            @CookieValue(name = AuthCookies.LOGIN_STATE, required = false) String state,
            HttpServletResponse response) {
        LoginResult result = authService.complete(request.code(), request.state(), state, request.visitorId());
        authCookies.removeLoginState(response);
        boolean isNewMember = result.signupToken() != null;
        if (isNewMember) {
            authCookies.addSignup(response, result.signupToken(), DraftKind.SIGNUP.getLifetime());
        } else {
            authCookies.addSession(response, result.sessionToken());
        }
        return new KakaoCompleteResponse(isNewMember, result.returnDraft(), result.draftExpired());
    }

    @Operation(summary = "가입 완료", description = "약관 동의와 만 14세 이상 확인을 받고 회원을 만든 뒤 바로 로그인")
    @PostMapping("/signup")
    public SignupResponse signup(
            @RequestBody SignupRequest request,
            @CookieValue(name = AuthCookies.SIGNUP, required = false) String signupToken,
            HttpServletResponse response) {
        LoginResult result = authService.signup(request, signupToken);
        authCookies.removeSignup(response);
        authCookies.addSession(response, result.sessionToken());
        return new SignupResponse(result.returnDraft(), result.draftExpired());
    }

    @Operation(summary = "로그아웃", description = "현재 브라우저만 로그아웃. 이미 로그아웃된 상태여도 성공")
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(
            @CookieValue(name = AuthCookies.SESSION, required = false) String sessionToken,
            HttpServletResponse response) {
        authService.logout(sessionToken);
        authCookies.removeSession(response);
    }
}
