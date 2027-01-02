package com.leets8th.habi.domain.report.validation;

import com.leets8th.habi.domain.report.enums.ReportPlan;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// 묶음을 합친 뒤의 검사. 각 묶음은 ChunkValidator를 이미 통과한 상태
// 최대 분량을 넘는 것은 가벼운 이탈로 보고 통과시킴. 기준은 표본 검수 뒤 조정
@Component
@RequiredArgsConstructor
public class ReportValidator {

    private final JsonMapper jsonMapper;

    // contents: 묶음 순서대로의 내용
    public Optional<ReportValidationFailure> validate(ReportPlan plan, List<String> contents) {
        ReportSpec spec = ReportSpec.of(plan);
        RepetitionFinder repetitionFinder = new RepetitionFinder();
        int totalLength = 0;
        int shortestSeq = 1;
        String shortestId = null;
        double shortestRatio = Double.MAX_VALUE;

        for (int seq = 1; seq <= contents.size(); seq++) {
            for (JsonNode chapter : jsonMapper.readTree(contents.get(seq - 1)).path("chapters")) {
                String id = chapter.path("chapterId").stringValue();
                // 뒤에 나온 묶음을 다시 만듦
                if (repetitionFinder.isRepeated(chapter)) {
                    return fail(seq, ValidationRule.REPETITION, id, "다른 장에 나온 문단이나 문장이 다시 나옴");
                }
                int length = ChapterText.length(chapter);
                double ratio = (double) length / spec.chapter(id).targetLength();
                totalLength += length;
                if (ratio < shortestRatio) {
                    shortestRatio = ratio;
                    shortestSeq = seq;
                    shortestId = id;
                }
            }
        }
        // 전체가 짧으면 목표에 비해 가장 짧은 장이 든 묶음을 다시 만듦
        if (totalLength < spec.minLength()) {
            return fail(shortestSeq, ValidationRule.LENGTH, shortestId,
                    "%d자 안팎이어야 함".formatted(spec.chapter(shortestId).targetLength()));
        }
        return Optional.empty();
    }

    private Optional<ReportValidationFailure> fail(int seq, ValidationRule rule, String chapterId, String reason) {
        return Optional.of(new ReportValidationFailure(seq, new ValidationFailure(rule, chapterId, reason)));
    }
}
