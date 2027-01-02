package com.leets8th.habi.domain.calc.controller;

import com.leets8th.habi.domain.calc.dto.request.F01Request;
import com.leets8th.habi.domain.calc.dto.response.F01Response;
import com.leets8th.habi.domain.calc.service.F01Service;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 로그인 없이 쓰는 무료 계산 API
@RestController
@RequestMapping("/api/calc")
@RequiredArgsConstructor
public class CalcController {

    private final F01Service f01Service;

    // 미래 결산
    @PostMapping("/f01")
    public F01Response calculateF01(@Valid @RequestBody F01Request request) {
        return f01Service.calculate(request);
    }
}
