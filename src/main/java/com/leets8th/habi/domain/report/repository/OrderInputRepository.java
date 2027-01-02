package com.leets8th.habi.domain.report.repository;

import java.time.OffsetDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

// 유료 주문의 생일과 분석값 삭제. 저장은 주문을 만들 때 주문 쪽에서 함
@Repository
@RequiredArgsConstructor
public class OrderInputRepository {

    private final JdbcClient jdbcClient;

    public int deleteByOrderId(Long orderId) {
        return jdbcClient.sql("DELETE FROM order_input WHERE order_id = :orderId")
                .param("orderId", orderId)
                .update();
    }

    // 더 쓸 일이 없는데 남아 있는 입력값의 주문
    // - 취소됐거나 실패로 닫힌 주문
    // - 결제 없이 만료된 주문. 승인이 늦게 올 수 있어(D-622) 바로 지우지 않음
    // - 마지막 생성이 성공한 주문
    // 결제된 주문의 생성 실패는 재시도나 운영자 재생성에 입력값이 필요하므로 넣지 않음
    public List<Long> findLeftoverOrderIds(OffsetDateTime expiredBefore) {
        return jdbcClient.sql("""
                        SELECT i.order_id
                        FROM order_input i
                        JOIN purchase_order o ON o.id = i.order_id
                        WHERE o.status IN ('CANCELED', 'FAILED')
                           OR (o.status = 'EXPIRED' AND o.updated_at < :expiredBefore)
                           OR (SELECT g.status FROM generation_job g
                               WHERE g.order_id = i.order_id ORDER BY g.id DESC LIMIT 1) = 'SUCCEEDED'
                        FOR UPDATE OF i
                        """)
                .param("expiredBefore", expiredBefore)
                .query(Long.class)
                .list();
    }
}
