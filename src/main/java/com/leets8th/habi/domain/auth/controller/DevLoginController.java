package com.leets8th.habi.domain.auth.controller;

import com.leets8th.habi.domain.auth.service.AuthCookies;
import com.leets8th.habi.domain.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// 카카오 없이 로그인하는 개발용 API. local 프로필을 직접 켰을 때만 생기고 그 밖에는 404
@Tag(name = "개발용")
@Profile("local & !prod")
@RestController
@RequiredArgsConstructor
public class DevLoginController {

    private final AuthService authService;
    private final AuthCookies authCookies;

    @Operation(summary = "테스트 회원으로 로그인", description = "이름이 같으면 같은 회원. 없으면 새로 만듦")
    @PostMapping("/api/dev/login")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void login(@RequestParam @Pattern(regexp = "[a-z0-9]{1,20}") String name, HttpServletResponse response) {
        authCookies.addSession(response, authService.loginAsTestMember(name));
    }
}
