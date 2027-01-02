package com.leets8th.habi.domain.entitlement.entity;

import com.leets8th.habi.domain.entitlement.enums.EntitlementSource;
import com.leets8th.habi.domain.product.enums.ProductCode;
import com.leets8th.habi.global.base.BaseEntity;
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

// 리포트를 볼 수 있는 권리. 주문 1건에 1개이고, 환불하면 지우지 않고 revokedAt을 기록
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Entitlement extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long orderId;

    @Column(nullable = false)
    private Long memberId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3)
    private ProductCode productCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EntitlementSource source;

    private OffsetDateTime revokedAt;
}
