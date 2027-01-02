package com.leets8th.habi.domain.entitlement.dto.response;

import com.leets8th.habi.domain.entitlement.enums.DisplayState;
import com.leets8th.habi.domain.entitlement.repository.PurchaseSnapshot;
import java.util.UUID;

public record ProductStateResponse(
        DisplayState state,
        String orderNo,
        UUID reportId,
        UUID voucherId,
        String stage,            // MAKING일 때만: PENDING, GENERATING, VALIDATING, RETRYING
        Integer completedChunks, // MAKING일 때만: 완료된 묶음 수(전체 3개)
        boolean retryable,       // RECOVERING일 때 다시 시도 버튼을 보여줄지
        boolean canceling,       // PAY_HOLD 중 결제 취소 처리 중
        boolean paymentExpired   // NONE 중 "결제가 완료되지 않았어요" 안내
) {

    public static ProductStateResponse none() {
        return new ProductStateResponse(DisplayState.NONE, null, null, null, null, null, false, false, false);
    }

    public static ProductStateResponse voucher(UUID voucherId) {
        return new ProductStateResponse(
                DisplayState.REWARD_UNUSED, null, null, voucherId, null, null, false, false, false);
    }

    public static ProductStateResponse from(PurchaseSnapshot snapshot) {
        DisplayState state = snapshot.displayState();
        return new ProductStateResponse(
                state,
                snapshot.orderNo(),
                state == DisplayState.READY || state == DisplayState.READY_NEW ? snapshot.reportId() : null,
                null,
                snapshot.stage(),
                state == DisplayState.MAKING ? snapshot.completedChunks() : null,
                snapshot.isRetryable(),
                snapshot.canceling(),
                snapshot.isPaymentExpired());
    }
}
