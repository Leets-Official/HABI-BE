package com.leets8th.habi.domain.report.repository;

import com.leets8th.habi.domain.report.entity.GenerationJob;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GenerationJobRepository extends JpaRepository<GenerationJob, Long> {

    // 진행 중인 작업. 한 주문에 최대 1건
    Optional<GenerationJob> findByOrderIdAndFinishedAtIsNull(Long orderId);
}
