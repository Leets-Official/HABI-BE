package com.leets8th.habi.domain.entitlement.repository;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

// 여러 기능의 테이블(주문·결제·권리·생성·리포트)을 한 번에 읽기만 하는 조회
// 생성과 리포트 테이블의 엔티티는 담당자가 만들 것이므로 여기서 만들지 않음
@Repository
@RequiredArgsConstructor
public class PurchaseSnapshotRepository {

    // 이중 결제로 나중 결제만 취소 중인 주문은 이미 승인된 결제가 있으므로 canceling이 아님
    private static final String FIND_BY_MEMBER = """
            SELECT o.order_no,
                   o.product_code,
                   o.status AS order_status,
                   o.created_at,
                   o.first_viewed_at IS NOT NULL AS viewed,
                   o.user_retried_at IS NOT NULL AS retried,
                   COALESCE(p.canceling AND NOT p.approved, false) AS canceling,
                   COALESCE(p.canceled AND NOT p.approved, false) AS refunded,
                   e.id IS NOT NULL AS entitled,
                   j.status AS job_status,
                   COALESCE(j.cost_cap_hit, false) AS cost_cap_hit,
                   COALESCE(j.completed_chunks, 0) AS completed_chunks,
                   r.public_id AS report_id,
                   COALESCE(r.target_fingerprint, i.target_fingerprint) AS target_fingerprint
            FROM purchase_order o
            LEFT JOIN entitlement e ON e.order_id = o.id AND e.revoked_at IS NULL
            LEFT JOIN order_input i ON i.order_id = o.id
            LEFT JOIN report r ON r.order_id = o.id
            LEFT JOIN LATERAL (
                SELECT bool_or(status = 'APPROVED') AS approved,
                       bool_or(status = 'CANCEL_REQUESTED') AS canceling,
                       bool_or(status = 'CANCELED') AS canceled
                FROM payment WHERE order_id = o.id
            ) p ON true
            LEFT JOIN LATERAL (
                SELECT g.status, g.cost_cap_hit,
                       (SELECT count(*) FROM generation_chunk c WHERE c.job_id = g.id AND c.status = 'SUCCEEDED')
                           AS completed_chunks
                FROM generation_job g WHERE g.order_id = o.id ORDER BY g.id DESC LIMIT 1
            ) j ON true
            WHERE o.member_id = :memberId
            ORDER BY o.id DESC
            """;

    private final JdbcClient jdbcClient;

    // 최신 주문부터
    public List<PurchaseSnapshot> findByMemberId(Long memberId) {
        return jdbcClient.sql(FIND_BY_MEMBER)
                .param("memberId", memberId)
                .query(PurchaseSnapshot.class)
                .list();
    }
}
