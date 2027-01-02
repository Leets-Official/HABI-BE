package com.leets8th.habi.domain.auth.repository;

import com.leets8th.habi.domain.auth.entity.LoginSession;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface LoginSessionRepository extends JpaRepository<LoginSession, Long> {

    @Query("""
            select s from LoginSession s join Member m on m.id = s.memberId
            where s.tokenHash = :tokenHash and s.expiresAt > :now and m.withdrawnAt is null
            """)
    Optional<LoginSession> findValid(String tokenHash, OffsetDateTime now);

    @Modifying
    @Query("delete from LoginSession s where s.tokenHash = :tokenHash")
    int deleteByTokenHash(String tokenHash);

    @Modifying
    @Query("delete from LoginSession s where s.expiresAt <= :now")
    int deleteExpired(OffsetDateTime now);
}
