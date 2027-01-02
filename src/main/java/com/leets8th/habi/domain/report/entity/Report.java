package com.leets8th.habi.domain.report.entity;

import com.leets8th.habi.global.base.BaseUpdatableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

// 완성된 리포트. 주문 1건에 1개이고, 정보를 다시 입력하면 내용을 교체 (FN-MY-09)
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Report extends BaseUpdatableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private UUID publicId; // 주소에 쓰는 값

    @Column(nullable = false, unique = true)
    private Long orderId;

    // 완성되면 주문의 분석값이 지워지므로, 화면에 필요한 값(사주 표, 오행 분포 등)도 여기에 함께 저장
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private String content;

    @Column(nullable = false, length = 64)
    private String targetFingerprint; // 같은 대상인지 비교하는 값 (D-625)

    @Column(length = 30)
    private String lastChapterId; // 이어서 읽기

    public Report(Long orderId, String content, String targetFingerprint) {
        this.publicId = UUID.randomUUID();
        this.orderId = orderId;
        this.content = content;
        this.targetFingerprint = targetFingerprint;
    }
}
