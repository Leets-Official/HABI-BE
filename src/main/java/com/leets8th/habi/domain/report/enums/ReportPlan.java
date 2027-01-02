package com.leets8th.habi.domain.report.enums;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.IntStream;
import lombok.Getter;

// 상품별로 리포트를 몇 묶음으로 나누고, 묶음마다 어느 장을 쓰는지 (유료 리포트 프롬프트 설계 09절)
// 첫 번째 값은 주문당 AI 비용 상한(원) (FN-GEN-04)
// TODO #11이 합쳐지면 ProductCode와 연결
public enum ReportPlan {

    M01(300, 8, 12),
    M02(500, 7, 14, 16),
    M03(500, 6, 11, 16),
    M04(500, 6, 12, 14);

    @Getter
    private final BigDecimal costCapKrw;

    private final int[] lastChapters; // 묶음별 마지막 장 번호

    @Getter
    private final int chunkCount;

    ReportPlan(int costCapKrw, int... lastChapters) {
        this.costCapKrw = BigDecimal.valueOf(costCapKrw);
        this.lastChapters = lastChapters;
        this.chunkCount = lastChapters.length;
    }

    // seq번째 묶음이 쓸 장. 예: M01의 2번째 묶음은 C09 ~ C12
    public List<String> chapterIds(int seq) {
        int first = seq == 1 ? 1 : lastChapters[seq - 2] + 1;
        return IntStream.rangeClosed(first, lastChapters[seq - 1])
                .mapToObj("C%02d"::formatted)
                .toList();
    }
}
