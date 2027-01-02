package com.leets8th.habi.domain.auth.dto.response;

import com.leets8th.habi.domain.auth.dto.ReturnDraft;

public record SignupResponse(ReturnDraft returnDraft, boolean returnDraftExpired) {
}
