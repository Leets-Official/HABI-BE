package com.leets8th.habi.domain.auth.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record KakaoCompleteRequest(
        @NotBlank @Size(max = 1000) String code,
        @NotBlank @Size(max = 100) String state,
        @Size(max = 64) String visitorId
) {
}
