package com.leets8th.habi.domain.product.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

// 유료 상품 4종. 화면의 금액은 믿지 않고 항상 여기 가격을 사용. 선언 순서가 목록 순서
@Getter
@RequiredArgsConstructor
public enum ProductCode {

    M01("2027 신년운세", "2027년, 언제 무엇을 준비할까?", "나", 1_000, 12, true),
    M02("개인 종합 사주", "나는 왜 비슷한 선택을 반복할까?", "나", 4_900, 16, true),
    M03("연애 종합 궁합", "우리는 어디서 잘 맞고 언제 엇갈릴까?", "나와 상대", 4_900, 16, false),
    M04("그 사람 사용설명서", "이 사람에게 어떻게 말을 건넬까?", "상대 한 명", 4_900, 14, false);

    private final String title;
    private final String question;
    private final String target;
    private final int price;
    private final int chapterCount;
    private final boolean oncePerMember; // 회원당 한 번만 살 수 있음 (D-554)

    // 이벤트로 받는 무료 이용권은 신년운세에만 쓸 수 있음
    public boolean isVoucherUsable() {
        return this == M01;
    }
}
