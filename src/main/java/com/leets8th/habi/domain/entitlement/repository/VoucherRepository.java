package com.leets8th.habi.domain.entitlement.repository;

import com.leets8th.habi.domain.entitlement.entity.Voucher;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface VoucherRepository extends JpaRepository<Voucher, Long> {

    @Query("""
            select v from Voucher v
            where v.memberId = :memberId and v.status = com.leets8th.habi.domain.entitlement.enums.VoucherStatus.AVAILABLE
              and (v.expiresAt is null or v.expiresAt > :now)
            order by v.id
            """)
    List<Voucher> findUsable(Long memberId, OffsetDateTime now);

    // 상태를 조건에 넣은 UPDATE. 동시에 두 번 눌러도 1을 받는 쪽은 하나뿐
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Voucher v set v.status = com.leets8th.habi.domain.entitlement.enums.VoucherStatus.USED, v.usedOrderId = :orderId
            where v.publicId = :publicId and v.memberId = :memberId and v.status = com.leets8th.habi.domain.entitlement.enums.VoucherStatus.AVAILABLE
              and (v.expiresAt is null or v.expiresAt > :now)
            """)
    int use(UUID publicId, Long memberId, Long orderId, OffsetDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Voucher v set v.status = com.leets8th.habi.domain.entitlement.enums.VoucherStatus.AVAILABLE, v.usedOrderId = null
            where v.usedOrderId = :orderId and v.status = com.leets8th.habi.domain.entitlement.enums.VoucherStatus.USED
            """)
    int restore(Long orderId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Voucher v set v.status = com.leets8th.habi.domain.entitlement.enums.VoucherStatus.REVOKED
            where v.memberId = :memberId and v.status = com.leets8th.habi.domain.entitlement.enums.VoucherStatus.AVAILABLE
            """)
    int revokeUnused(Long memberId);
}
