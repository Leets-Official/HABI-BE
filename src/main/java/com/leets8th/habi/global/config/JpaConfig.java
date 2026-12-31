package com.leets8th.habi.global.config;

import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

// BaseEntity, BaseUpdatableEntity의 @CreatedDate, @LastModifiedDate 자동 입력 활성화
// 기본 시간 공급자는 LocalDateTime을 만들어 OffsetDateTime 필드에 넣을 수 없으므로 직접 지정
@Configuration
@EnableJpaAuditing(dateTimeProviderRef = "auditingDateTimeProvider")
public class JpaConfig {

    @Bean
    public DateTimeProvider auditingDateTimeProvider() {
        return () -> Optional.of(OffsetDateTime.now());
    }
}
