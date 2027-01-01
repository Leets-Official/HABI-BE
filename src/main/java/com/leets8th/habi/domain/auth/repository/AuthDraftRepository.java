package com.leets8th.habi.domain.auth.repository;

import com.leets8th.habi.domain.auth.entity.AuthDraft;
import com.leets8th.habi.domain.auth.enums.DraftKind;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface AuthDraftRepository extends JpaRepository<AuthDraft, Long> {

    Optional<AuthDraft> findByTokenHashAndKind(String tokenHash, DraftKind kind);

    // 동시에 두 번 사용해도 1을 받는 쪽은 하나뿐
    @Modifying
    @Query("delete from AuthDraft d where d.id = :id")
    int consume(Long id);

    @Modifying
    @Query("delete from AuthDraft d where d.expiresAt <= :now")
    int deleteExpired(OffsetDateTime now);
}
