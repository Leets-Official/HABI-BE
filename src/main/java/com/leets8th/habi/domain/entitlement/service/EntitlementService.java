package com.leets8th.habi.domain.entitlement.service;

import com.leets8th.habi.domain.entitlement.entity.Voucher;
import com.leets8th.habi.domain.entitlement.enums.EntitlementSource;
import com.leets8th.habi.domain.entitlement.repository.EntitlementRepository;
import com.leets8th.habi.domain.entitlement.repository.VoucherRepository;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

// 권리와 이용권을 바꾸는 유일한 곳. 결제 방식은 알지 못함
// 주문 상태와 함께 바뀌어야 하므로, 부르는 쪽의 트랜잭션 안에서만 실행됨(MANDATORY)
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class EntitlementService {

    private final EntitlementRepository entitlementRepository;
    private final VoucherRepository voucherRepository;

    // true면 이 주문에 유효한 권리가 있음. 승인 통지가 두 번 와도 결과가 같음
    // false면 다른 주문으로 이미 가진 상품이거나 이미 회수한 권리. 부르는 쪽이 결제를 취소해야 함 (PAY-08)
    public boolean issue(Long orderId, EntitlementSource source) {
        if (entitlementRepository.insertIfAbsent(orderId, source.name(), OffsetDateTime.now()) == 1) {
            return true;
        }
        return entitlementRepository.findByOrderId(orderId)
                .filter(entitlement -> entitlement.getRevokedAt() == null)
                .isPresent();
    }

    public void revoke(Long orderId) {
        entitlementRepository.revoke(orderId, OffsetDateTime.now());
    }

    public UUID grantVoucher(Long memberId) {
        return voucherRepository.save(new Voucher(memberId)).getPublicId();
    }

    // false면 이미 썼거나, 회수됐거나, 남의 이용권
    public boolean useVoucher(UUID voucherId, Long memberId, Long orderId) {
        return voucherRepository.use(voucherId, memberId, orderId, OffsetDateTime.now()) == 1;
    }

    // 이용권으로 만들다 실패하면 되돌려 줌 (D-588). 권리도 함께 회수해야 다시 쓸 수 있음
    public void restoreVoucher(Long orderId) {
        if (voucherRepository.restore(orderId) == 1) {
            revoke(orderId);
        }
    }

    // 부정 참여 확인 시 쓰지 않은 이용권만 회수 (D-578)
    public int revokeUnusedVouchers(Long memberId) {
        return voucherRepository.revokeUnused(memberId);
    }
}
