package com.leets8th.habi.domain.report.repository;

import com.leets8th.habi.domain.report.entity.GenerationJob;
import com.leets8th.habi.domain.report.enums.JobStatus;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface GenerationJobRepository extends JpaRepository<GenerationJob, Long> {

    // 진행 중인 작업. 한 주문에 최대 1건
    Optional<GenerationJob> findByOrderIdAndFinishedAtIsNull(Long orderId);

    // 이 주문의 마지막 작업
    Optional<GenerationJob> findFirstByOrderIdOrderByIdDesc(Long orderId);

    // 끝나지 않은 작업 중 가장 먼저 등록된 것
    Optional<GenerationJob> findFirstByFinishedAtIsNullOrderById();

    // 여러 묶음이 동시에 상태를 바꿔도 다른 칸을 덮어쓰지 않도록 상태만 변경
    @Modifying
    @Query("update GenerationJob j set j.status = :status where j.id = :jobId and j.finishedAt is null")
    int updateStatus(Long jobId, JobStatus status);

    // 여러 묶음이 동시에 더해도 빠지지 않도록 DB에서 더함
    @Modifying
    @Query("update GenerationJob j set j.costKrw = j.costKrw + :costKrw where j.id = :jobId")
    int addCost(Long jobId, BigDecimal costKrw);

    // 이 주문의 모든 작업에 쓴 비용. 작업이 없으면 비어 있음
    @Query("select sum(j.costKrw) from GenerationJob j where j.orderId = :orderId")
    Optional<BigDecimal> sumCostByOrderId(Long orderId);

    // 묶음은 DB에서 함께 지워짐(ON DELETE CASCADE). 비용 기록이 남아 있으면 지우지 않음
    @Modifying
    @Query("""
            delete from GenerationJob j where j.finishedAt < :before
            and not exists (select c.id from CostLog c where c.jobId = j.id)
            """)
    int deleteFinishedBefore(OffsetDateTime before);
}
