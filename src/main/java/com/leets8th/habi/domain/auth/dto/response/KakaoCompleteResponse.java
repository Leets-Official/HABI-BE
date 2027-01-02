package com.leets8th.habi.domain.auth.dto.response;

import com.leets8th.habi.domain.auth.dto.ReturnDraft;

// 신규 회원이면 returnDraft는 비어 있고, 가입 완료 응답에서 내려줌
public record KakaoCompleteResponse(boolean isNewMember, ReturnDraft returnDraft, boolean returnDraftExpired) {
}
