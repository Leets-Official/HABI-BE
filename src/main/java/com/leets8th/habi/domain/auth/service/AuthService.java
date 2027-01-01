package com.leets8th.habi.domain.auth.service;

import com.leets8th.habi.domain.auth.client.KakaoClient;
import com.leets8th.habi.domain.auth.config.AuthProperties;
import com.leets8th.habi.domain.auth.dto.ReturnDraft;
import com.leets8th.habi.domain.auth.dto.request.SignupRequest;
import com.leets8th.habi.domain.auth.enums.DraftKind;
import com.leets8th.habi.domain.member.entity.Member;
import com.leets8th.habi.domain.member.repository.MemberRepository;
import com.leets8th.habi.global.error.ErrorStatus;
import com.leets8th.habi.global.error.GeneralException;
import com.leets8th.habi.global.security.TokenGenerator;
import java.time.OffsetDateTime;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    // 초안이 만료돼 지워진 뒤에도 "이어갈 수 없음"을 안내할 수 있게, 초안이 있었다는 표시를 state에 남김
    private static final String HAS_DRAFT = ".d";

    private final KakaoClient kakaoClient;
    private final AuthDraftService authDraftService;
    private final SessionService sessionService;
    private final MemberRepository memberRepository;
    private final AuthProperties authProperties;

    public record LoginStart(String state, String authorizeUrl) {
    }

    // 기존 회원이면 sessionToken, 신규면 signupToken만 있음
    public record LoginResult(String sessionToken, String signupToken, ReturnDraft returnDraft, boolean draftExpired) {
    }

    // 약관 동의를 기다리는 동안 보관하는 값. 아직 회원이 아님 (AUTH-02)
    record PendingSignup(String kakaoId, String visitorId, ReturnDraft returnDraft,
                         OffsetDateTime draftExpiresAt, boolean draftExpired) {
    }

    record LoginDraft(ReturnDraft returnDraft, OffsetDateTime expiresAt) {
    }

    public LoginStart start(ReturnDraft returnDraft) {
        String state = TokenGenerator.generate() + (returnDraft == null ? "" : HAS_DRAFT);
        String authorizeUrl = kakaoClient.createAuthorizeUrl(state);
        if (returnDraft != null) {
            authDraftService.save(state, DraftKind.LOGIN, new LoginDraft(
                    returnDraft, OffsetDateTime.now().plus(DraftKind.LOGIN.getLifetime())));
        }
        return new LoginStart(state, authorizeUrl);
    }

    // 카카오 응답을 기다리는 동안 DB 커넥션을 잡지 않도록 이 메서드에는 트랜잭션을 걸지 않음
    public LoginResult complete(String code, String state, String stateCookie, String visitorId) {
        // 로그인을 시작한 브라우저가 맞는지 확인. 공격자가 자기 계정으로 로그인시키는 것을 막음
        if (!state.equals(stateCookie)) {
            throw new GeneralException(ErrorStatus.KAKAO_LOGIN_FAILED);
        }
        String kakaoId = kakaoClient.fetchKakaoId(code);

        Optional<LoginDraft> draft = authDraftService.consume(state, DraftKind.LOGIN, LoginDraft.class);
        ReturnDraft returnDraft = draft.map(LoginDraft::returnDraft).orElse(null);
        boolean draftExpired = draft.isEmpty() && state.endsWith(HAS_DRAFT);

        Optional<Member> member = memberRepository.findByKakaoId(kakaoId);
        if (member.isEmpty()) {
            String signupToken = TokenGenerator.generate();
            authDraftService.save(signupToken, DraftKind.SIGNUP, new PendingSignup(kakaoId, visitorId, returnDraft,
                    draft.map(LoginDraft::expiresAt).orElse(null), draftExpired));
            return new LoginResult(null, signupToken, null, draftExpired);
        }
        String sessionToken = login(member.get().getId(), visitorId);
        return new LoginResult(sessionToken, null, returnDraft, draftExpired);
    }

    @Transactional
    public LoginResult signup(SignupRequest request, String signupToken) {
        if (signupToken == null) {
            throw new GeneralException(ErrorStatus.AUTH_REQUIRED);
        }
        if (!Boolean.TRUE.equals(request.termsAgreed()) || !Boolean.TRUE.equals(request.ageConfirmed())) {
            throw new GeneralException(ErrorStatus.TERMS_REQUIRED);
        }
        PendingSignup pending = authDraftService.consume(signupToken, DraftKind.SIGNUP, PendingSignup.class)
                .orElseThrow(() -> new GeneralException(ErrorStatus.AUTH_REQUIRED));

        Long memberId = registerMember(pending.kakaoId(), false);
        String sessionToken = login(memberId, pending.visitorId());

        // 약관을 읽는 동안 하던 일의 보관 기한(15분)이 지났을 수 있음
        boolean expiredNow = pending.returnDraft() != null && pending.draftExpiresAt().isBefore(OffsetDateTime.now());
        return new LoginResult(sessionToken, null,
                expiredNow ? null : pending.returnDraft(), pending.draftExpired() || expiredNow);
    }

    @Transactional
    public String loginAsTestMember(String name) {
        return login(registerMember("test-" + name, true), null);
    }

    public void logout(String sessionToken) {
        if (sessionToken != null) {
            sessionService.delete(sessionToken);
        }
    }

    private Long registerMember(String kakaoId, boolean testAccount) {
        OffsetDateTime now = OffsetDateTime.now();
        boolean created = memberRepository.insertIfAbsent(kakaoId, testAccount, now) == 1;
        Long memberId = memberRepository.findByKakaoId(kakaoId).orElseThrow().getId();
        if (created) {
            memberRepository.insertConsent(memberId, "TERMS", authProperties.termsVersion(), now);
            memberRepository.insertConsent(memberId, "AGE_14", authProperties.termsVersion(), now);
        }
        return memberId;
    }

    private String login(Long memberId, String visitorId) {
        if (visitorId != null && !visitorId.isBlank()) {
            memberRepository.linkVisitor(visitorId, memberId, OffsetDateTime.now());
        }
        return sessionService.create(memberId);
    }
}
