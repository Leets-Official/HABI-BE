package com.leets8th.habi.global.security;

import io.swagger.v3.oas.annotations.Parameter;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

// 로그인한 회원의 id를 컨트롤러에서 받는 방법: (@LoginMember Long memberId)
// 로그인 없이도 열어 둔 API에서는 비회원이면 null
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Parameter(hidden = true)
@AuthenticationPrincipal
public @interface LoginMember {
}
