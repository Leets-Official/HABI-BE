package com.leets8th.habi.domain.entitlement.entity;

import com.leets8th.habi.domain.entitlement.enums.VoucherStatus;
import com.leets8th.habi.global.base.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 신년운세 무료 이용권
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Voucher extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long memberId;

    private Long usedOrderId;

    @Column(nullable = false, unique = true)
    private UUID publicId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private VoucherStatus status;

    private OffsetDateTime expiresAt; // 기한이 없으면 null (D-563)

    public Voucher(Long memberId) {
        this.memberId = memberId;
        this.publicId = UUID.randomUUID();
        this.status = VoucherStatus.AVAILABLE;
    }
}
