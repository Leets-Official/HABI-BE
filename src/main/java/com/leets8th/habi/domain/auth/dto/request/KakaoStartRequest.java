package com.leets8th.habi.domain.auth.dto.request;

import com.leets8th.habi.domain.auth.dto.ReturnDraft;
import jakarta.validation.Valid;

public record KakaoStartRequest(@Valid ReturnDraft returnDraft) {
}
