package com.leets8th.habi.domain.entitlement.repository;

import com.leets8th.habi.domain.entitlement.enums.DisplayState;
import com.leets8th.habi.domain.product.enums.ProductCode;
import java.time.OffsetDateTime;
import java.util.UUID;

// 주문 1건에 얽힌 상태를 모은 값. 표시 상태는 여기서만 판정
public record PurchaseSnapshot(
        String orderNo,
        ProductCode productCode,
        String orderStatus,
        OffsetDateTime createdAt,
        boolean viewed,
        boolean retried,
        boolean canceling,
        boolean refunded,
        boolean entitled,
        String jobStatus,
        boolean costCapHit,
        int completedChunks,
        UUID reportId,
        String targetFingerprint
) {

    public DisplayState displayState() {
        if (canceling) {
            return DisplayState.PAY_HOLD;
        }
        return switch (orderStatus) {
            case "PENDING" -> DisplayState.PAY_CHECKING;
            case "HOLD" -> DisplayState.PAY_HOLD;
            case "PAID" -> entitled ? reportState() : refundedOrNone();
            default -> refundedOrNone();
        };
    }

    private DisplayState reportState() {
        if (reportId != null) {
            return viewed ? DisplayState.READY : DisplayState.READY_NEW;
        }
        return "FAILED".equals(jobStatus) ? DisplayState.RECOVERING : DisplayState.MAKING;
    }

    // 돈이 나가지 않은 미결제·결제 실패와, 냈다가 돌려받은 환불을 구분
    private DisplayState refundedOrNone() {
        return refunded ? DisplayState.REFUNDED : DisplayState.NONE;
    }

    public boolean isPaymentExpired() {
        return "EXPIRED".equals(orderStatus) && !refunded;
    }

    // 사용자가 직접 다시 시도할 수 있는 건 한 번뿐이고, 비용 상한에 걸리면 불가 (D-623)
    public boolean isRetryable() {
        return displayState() == DisplayState.RECOVERING && !retried && !costCapHit;
    }

    public String stage() {
        if (displayState() != DisplayState.MAKING) {
            return null;
        }
        return switch (jobStatus == null ? "QUEUED" : jobStatus) {
            case "RUNNING" -> "GENERATING";
            case "VERIFYING" -> "VALIDATING";
            case "REWRITING" -> "RETRYING";
            default -> "PENDING";
        };
    }
}
