package com.leets8th.habi.domain.entitlement.repository;

import com.leets8th.habi.domain.entitlement.entity.Entitlement;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface EntitlementRepository extends JpaRepository<Entitlement, Long> {

    Optional<Entitlement> findByOrderId(Long orderId);

    // 회원과 상품은 주문에서 가져와 서로 어긋날 수 없게 함
    // 이 주문에 이미 발급했거나, M01·M02를 다른 주문으로 이미 갖고 있으면 0 (유일 인덱스가 판정)
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO entitlement (order_id, member_id, product_code, source, created_at)
            SELECT id, member_id, product_code, :source, :now FROM purchase_order WHERE id = :orderId
            ON CONFLICT DO NOTHING
            """)
    int insertIfAbsent(Long orderId, String source, OffsetDateTime now);

    @Modifying(clearAutomatically = true)
    @Query("update Entitlement e set e.revokedAt = :now where e.orderId = :orderId and e.revokedAt is null")
    int revoke(Long orderId, OffsetDateTime now);
}
