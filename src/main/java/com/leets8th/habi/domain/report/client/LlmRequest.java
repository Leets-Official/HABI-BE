package com.leets8th.habi.domain.report.client;

import com.leets8th.habi.domain.report.enums.ReportPlan;
import java.util.List;

// 묶음 1개의 생성 요청. 회원, 주문 번호, 생일은 넣지 않음 (FN-GEN-02)
// analysis는 서버의 분석값(JSON). 실제 AI에 보낼 때는 연주·월주·시주 글자를 빼야 함 (D-630)
// rewriteReason은 검사에 걸려 다시 쓸 때만 있고, 처음이면 null
public record LlmRequest(ReportPlan plan, int seq, List<String> chapterIds, String analysis, String rewriteReason) {

    public LlmRequest rewrite(String reason) {
        return new LlmRequest(plan, seq, chapterIds, analysis, reason);
    }

    // 분석값이 로그에 남지 않게 함
    @Override
    public String toString() {
        return "LlmRequest[plan=%s, seq=%d]".formatted(plan, seq);
    }
}
