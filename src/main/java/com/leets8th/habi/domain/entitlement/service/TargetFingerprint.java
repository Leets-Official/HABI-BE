package com.leets8th.habi.domain.entitlement.service;

import com.leets8th.habi.domain.entitlement.dto.request.OrderCheckRequest.BirthInput;
import com.leets8th.habi.global.security.DataEncryptor;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// 같은 상대로 산 적이 있는지 비교하는 값. 생일 원본은 남지 않고, 회원마다 달라 계정끼리 비교할 수 없음 (D-555)
@Component
@RequiredArgsConstructor
public class TargetFingerprint {

    private final DataEncryptor dataEncryptor;

    // TODO 만세력 변환이 들어오면 음력을 양력으로 바꾼 뒤 계산. 지금은 같은 사람을 양력과 음력으로 따로 넣으면 다르게 봄
    public String of(Long memberId, BirthInput birth) {
        return dataEncryptor.fingerprint(String.join("|",
                memberId.toString(), birth.birthDate(), birth.calendarType(), String.valueOf(Boolean.TRUE.equals(birth.leapMonth()))));
    }
}
