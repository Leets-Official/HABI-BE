package com.leets8th.habi.domain.setting.controller;

import com.leets8th.habi.domain.setting.dto.response.ConfigResponse;
import com.leets8th.habi.domain.setting.service.AppSettingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "공통")
@RestController
@RequiredArgsConstructor
public class ConfigController {

    private final AppSettingService appSettingService;

    @Operation(summary = "앱 설정", description = "화면 표시용이라 5분 캐시. 주문을 받을지는 서버가 그때그때 다시 확인")
    @GetMapping("/api/config")
    public ResponseEntity<ConfigResponse> config() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic())
                .body(ConfigResponse.from(appSettingService.findEnabled()));
    }
}
