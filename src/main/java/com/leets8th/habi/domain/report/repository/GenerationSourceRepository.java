package com.leets8th.habi.domain.report.repository;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

// 주문 쪽 테이블을 읽기만 하는 조회. 주문 엔티티는 주문 담당자가 만들 것이므로 여기서 만들지 않음
@Repository
@RequiredArgsConstructor
public class GenerationSourceRepository {

    private final JdbcClient jdbcClient;

    // 같은 주문의 생성 요청이 동시에 와도 하나씩 처리하도록 주문 행을 잠금. 주문이 없으면 false
    public boolean lockOrder(Long orderId) {
        return jdbcClient.sql("SELECT id FROM purchase_order WHERE id = :orderId FOR UPDATE")
                .param("orderId", orderId)
                .query(Long.class)
                .optional()
                .isPresent();
    }

    public Optional<GenerationSource> findByOrderId(Long orderId) {
        return jdbcClient.sql("""
                        SELECT o.product_code,
                               CAST(i.analysis AS text) AS analysis,
                               i.rule_version,
                               i.target_fingerprint
                        FROM purchase_order o
                        JOIN order_input i ON i.order_id = o.id
                        WHERE o.id = :orderId
                        """)
                .param("orderId", orderId)
                .query(GenerationSource.class)
                .optional();
    }
}
