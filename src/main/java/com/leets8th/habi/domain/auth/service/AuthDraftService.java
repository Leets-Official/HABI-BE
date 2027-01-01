package com.leets8th.habi.domain.auth.service;

import com.leets8th.habi.domain.auth.entity.AuthDraft;
import com.leets8th.habi.domain.auth.enums.DraftKind;
import com.leets8th.habi.domain.auth.repository.AuthDraftRepository;
import com.leets8th.habi.global.security.DataEncryptor;
import com.leets8th.habi.global.security.TokenGenerator;
import java.time.OffsetDateTime;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
public class AuthDraftService {

    private final AuthDraftRepository authDraftRepository;
    private final DataEncryptor dataEncryptor;
    private final JsonMapper jsonMapper;

    @Transactional
    public void save(String token, DraftKind kind, Object payload) {
        authDraftRepository.save(new AuthDraft(
                TokenGenerator.hash(token),
                kind,
                dataEncryptor.encrypt(jsonMapper.writeValueAsString(payload)),
                OffsetDateTime.now().plus(kind.getLifetime())));
    }

    // 1회용. 없거나, 만료됐거나, 이미 사용했으면 빈 값
    @Transactional
    public <T> Optional<T> consume(String token, DraftKind kind, Class<T> type) {
        return authDraftRepository.findByTokenHashAndKind(TokenGenerator.hash(token), kind)
                .filter(draft -> authDraftRepository.consume(draft.getId()) == 1)
                .filter(draft -> draft.getExpiresAt().isAfter(OffsetDateTime.now()))
                .map(draft -> jsonMapper.readValue(dataEncryptor.decrypt(draft.getPayloadEncrypted()), type));
    }
}
