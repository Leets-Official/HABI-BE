package com.leets8th.habi.domain.member.entity;

import com.leets8th.habi.global.base.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.OffsetDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 32, unique = true)
    private String kakaoId; // 탈퇴하면 null

    @Column(nullable = false)
    private OffsetDateTime termsAgreedAt;

    @Column(nullable = false)
    private OffsetDateTime ageConfirmedAt;

    @Column(nullable = false)
    private boolean testAccount;

    private OffsetDateTime profilePromptDeclinedAt;

    private OffsetDateTime guestLinkDeclinedAt;

    private OffsetDateTime withdrawnAt;
}
