package com.leets8th.habi.domain.entitlement.service;

import com.leets8th.habi.domain.entitlement.dto.request.OrderCheckRequest.BirthInput;
import com.leets8th.habi.domain.saju.BirthInputValidator;
import com.leets8th.habi.domain.saju.CalendarType;
import com.leets8th.habi.global.security.DataEncryptor;
import java.time.LocalDate;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// 같은 상대로 산 적이 있는지 비교하는 값. 생일 원본은 남지 않고, 회원마다 달라 계정끼리 비교할 수 없음 (D-555)
@Component
@RequiredArgsConstructor
public class TargetFingerprint {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final DataEncryptor dataEncryptor;
    private final BirthInputValidator birthInputValidator;

    // 양력으로 바꾼 생일로 만들어, 같은 사람을 음력으로 넣어도 같은 값이 나옴. 잘못된 생일이면 예외
    public String of(Long memberId, BirthInput birth) {
        LocalDate solarDate = birthInputValidator.validate(CalendarType.valueOf(birth.calendarType()),
                birth.birthDate(), Boolean.TRUE.equals(birth.leapMonth()), null, LocalDate.now(SEOUL)).solarDate();
        return dataEncryptor.fingerprint(memberId + "|" + solarDate);
    }
}
