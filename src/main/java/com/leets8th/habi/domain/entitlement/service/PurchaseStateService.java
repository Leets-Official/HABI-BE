package com.leets8th.habi.domain.entitlement.service;

import com.leets8th.habi.domain.entitlement.dto.request.OrderCheckRequest;
import com.leets8th.habi.domain.entitlement.dto.response.OrderCheckResponse;
import com.leets8th.habi.domain.entitlement.dto.response.ProductStateResponse;
import com.leets8th.habi.domain.entitlement.entity.Voucher;
import com.leets8th.habi.domain.entitlement.enums.CheckResult;
import com.leets8th.habi.domain.entitlement.enums.DisplayState;
import com.leets8th.habi.domain.entitlement.repository.PurchaseSnapshot;
import com.leets8th.habi.domain.entitlement.repository.PurchaseSnapshotRepository;
import com.leets8th.habi.domain.entitlement.repository.VoucherRepository;
import com.leets8th.habi.domain.product.enums.ProductCode;
import com.leets8th.habi.domain.setting.enums.SettingKey;
import com.leets8th.habi.domain.setting.service.AppSettingService;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PurchaseStateService {

    private final PurchaseSnapshotRepository purchaseSnapshotRepository;
    private final VoucherRepository voucherRepository;
    private final AppSettingService appSettingService;
    private final TargetFingerprint targetFingerprint;

    public Map<ProductCode, ProductStateResponse> findStates(Long memberId) {
        List<PurchaseSnapshot> snapshots = purchaseSnapshotRepository.findByMemberId(memberId);
        Optional<Voucher> voucher = findVoucher(memberId);
        Map<ProductCode, ProductStateResponse> states = new EnumMap<>(ProductCode.class);
        Arrays.stream(ProductCode.values())
                .forEach(code -> states.put(code, findState(code, snapshots, voucher)));
        return states;
    }

    // 진행 중이거나 볼 수 있는 것 > 이용권 > 마지막 주문의 환불·미결제 안내
    private ProductStateResponse findState(
            ProductCode productCode, List<PurchaseSnapshot> snapshots, Optional<Voucher> voucher) {
        List<PurchaseSnapshot> mine = snapshots.stream()
                .filter(snapshot -> snapshot.productCode() == productCode).toList();
        return mine.stream().filter(snapshot -> snapshot.displayState().isActive()).findFirst()
                .map(ProductStateResponse::from)
                .or(() -> voucher.filter(v -> productCode.isVoucherUsable())
                        .map(v -> ProductStateResponse.voucher(v.getPublicId())))
                .or(() -> mine.stream().findFirst().map(ProductStateResponse::from))
                .orElseGet(ProductStateResponse::none);
    }

    // 화면이 부르는 확인. 그 사이 상태가 바뀔 수 있으므로 주문을 만들 때 서버가 다시 확인해야 함
    public OrderCheckResponse check(Long memberId, OrderCheckRequest request) {
        ProductCode productCode = request.productCode();
        // 산 적이 없어도 상대 생일은 항상 검사 (FN-IN-08)
        String partnerFingerprint = productCode.isOncePerMember()
                ? null : targetFingerprint.of(memberId, request.partner());
        List<PurchaseSnapshot> active = purchaseSnapshotRepository.findByMemberId(memberId).stream()
                .filter(snapshot -> snapshot.productCode() == productCode && snapshot.displayState().isActive())
                .toList();

        // 결제 확인 중인 주문은 상대가 달라도 상품당 하나 (uq_order_pending)
        Optional<PurchaseSnapshot> pending = active.stream()
                .filter(snapshot -> snapshot.displayState() == DisplayState.PAY_CHECKING).findFirst();
        if (pending.isPresent()) {
            return OrderCheckResponse.of(CheckResult.ORDER_PENDING, pending.get());
        }

        Optional<PurchaseSnapshot> same = active.stream()
                .filter(snapshot -> productCode.isOncePerMember()
                        || partnerFingerprint.equals(snapshot.targetFingerprint()))
                .findFirst();
        if (same.isPresent()) {
            return OrderCheckResponse.of(resultOfSame(productCode, same.get()), same.get());
        }

        Set<SettingKey> enabled = appSettingService.findEnabled();
        if (productCode.isVoucherUsable() && enabled.contains(SettingKey.VOUCHER)) {
            Optional<Voucher> voucher = findVoucher(memberId);
            if (voucher.isPresent()) {
                return OrderCheckResponse.reward(voucher.get().getPublicId());
            }
        }
        return OrderCheckResponse.of(
                enabled.contains(SettingKey.salesOf(productCode)) ? CheckResult.OK : CheckResult.SALES_CLOSED);
    }

    private CheckResult resultOfSame(ProductCode productCode, PurchaseSnapshot snapshot) {
        if (snapshot.displayState() == DisplayState.PAY_HOLD) {
            return CheckResult.ORDER_PENDING;
        }
        if (productCode.isOncePerMember()) {
            return CheckResult.ALREADY_OWNED;
        }
        // 같은 상대의 리포트를 아직 만드는 중이면 막고, 완성됐으면 안내만 함
        return snapshot.reportId() == null ? CheckResult.ORDER_PENDING : CheckResult.SIMILAR_OWNED;
    }

    private Optional<Voucher> findVoucher(Long memberId) {
        return voucherRepository.findUsable(memberId, OffsetDateTime.now()).stream().findFirst();
    }
}
