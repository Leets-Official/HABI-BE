package com.leets8th.habi.domain.saju;

// 사주의 기둥 하나 (예: 무오)
// stem: 천간 번호 0~9 (갑=0), branch: 지지 번호 0~11 (자=0)
public record SajuPillar(int stem, int branch) {

    private static final String STEMS = "갑을병정무기경신임계";
    private static final String BRANCHES = "자축인묘진사오미신유술해";

    // 60갑자 번호로 만들기 (갑자=0 ~ 계해=59)
    public static SajuPillar fromIndex(int index) {
        return new SajuPillar(index % 10, index % 12);
    }

    public String koreanName() {
        return "" + STEMS.charAt(stem) + BRANCHES.charAt(branch);
    }
}
