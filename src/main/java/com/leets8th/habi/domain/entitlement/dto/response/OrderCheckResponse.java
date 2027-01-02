package com.leets8th.habi.domain.entitlement.dto.response;

import com.leets8th.habi.domain.entitlement.enums.CheckResult;
import com.leets8th.habi.domain.entitlement.repository.PurchaseSnapshot;
import java.time.OffsetDateTime;
import java.util.UUID;

// existing은 이미 있는 구매나 진행 중인 주문. voucherId는 REWARD_AVAILABLE일 때만
public record OrderCheckResponse(CheckResult result, Existing existing, UUID voucherId) {

    public record Existing(String orderNo, UUID reportId, OffsetDateTime createdAt) {
    }

    public static OrderCheckResponse of(CheckResult result) {
        return new OrderCheckResponse(result, null, null);
    }

    public static OrderCheckResponse of(CheckResult result, PurchaseSnapshot snapshot) {
        return new OrderCheckResponse(
                result, new Existing(snapshot.orderNo(), snapshot.reportId(), snapshot.createdAt()), null);
    }

    public static OrderCheckResponse reward(UUID voucherId) {
        return new OrderCheckResponse(CheckResult.REWARD_AVAILABLE, null, voucherId);
    }
}
