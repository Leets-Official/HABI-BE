package com.leets8th.habi.domain.member.repository;

import com.leets8th.habi.domain.member.entity.Member;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByKakaoId(String kakaoId);

    // 두 탭에서 동시에 가입해도 회원은 1명. 먼저 만들어진 회원이 있으면 0을 돌려줌
    // save()로 유일 제약 오류를 잡는 방식은 PostgreSQL에서 트랜잭션 전체가 실패하므로 쓰지 않음
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO member (kakao_id, terms_agreed_at, age_confirmed_at, test_account, created_at)
            VALUES (:kakaoId, :now, :now, :testAccount, :now)
            ON CONFLICT (kakao_id) DO NOTHING
            """)
    int insertIfAbsent(String kakaoId, boolean testAccount, OffsetDateTime now);

    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO consent (member_id, doc, version, agreed_at)
            VALUES (:memberId, :doc, :version, :now)
            ON CONFLICT DO NOTHING
            """)
    void insertConsent(Long memberId, String doc, String version, OffsetDateTime now);

    // 이미 다른 계정에 연결된 방문자 ID는 그대로 둠
    // 기존 회원 로그인은 카카오 호출 때문에 트랜잭션 없이 진행되므로 여기서 트랜잭션을 시작함
    @Transactional
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO visitor_link (visitor_id, member_id, linked_at)
            VALUES (:visitorId, :memberId, :now)
            ON CONFLICT DO NOTHING
            """)
    void linkVisitor(String visitorId, Long memberId, OffsetDateTime now);
}
