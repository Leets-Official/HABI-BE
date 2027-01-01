package com.leets8th.habi.domain.auth.entity;

import com.leets8th.habi.domain.auth.enums.DraftKind;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.OffsetDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 짧게 보관하는 1회용 데이터. 사용하거나 만료되면 행을 지움
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AuthDraft {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private DraftKind kind;

    @Column(nullable = false, columnDefinition = "text")
    private String payloadEncrypted;

    @Column(nullable = false)
    private OffsetDateTime expiresAt;

    public AuthDraft(String tokenHash, DraftKind kind, String payloadEncrypted, OffsetDateTime expiresAt) {
        this.tokenHash = tokenHash;
        this.kind = kind;
        this.payloadEncrypted = payloadEncrypted;
        this.expiresAt = expiresAt;
    }
}
