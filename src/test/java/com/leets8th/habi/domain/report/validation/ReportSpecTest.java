package com.leets8th.habi.domain.report.validation;

import static org.assertj.core.api.Assertions.assertThat;

import com.leets8th.habi.domain.report.enums.ReportPlan;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class ReportSpecTest {

    @ParameterizedTest
    @EnumSource(ReportPlan.class)
    void 묶음의_모든_장에_기준이_있다(ReportPlan plan) {
        List<String> chapterIds = IntStream.rangeClosed(1, plan.getChunkCount())
                .mapToObj(plan::chapterIds).flatMap(List::stream).toList();

        assertThat(ReportSpec.of(plan).chapters()).extracting(ChapterSpec::chapterId).isEqualTo(chapterIds);
    }

    // 프롬프트 설계 09절의 묶음별 목표 글자 수
    @ParameterizedTest
    @CsvSource({"M01, 1, 1760", "M01, 2, 2260", "M02, 1, 3900", "M02, 2, 4200", "M02, 3, 1400",
            "M03, 1, 2900", "M03, 2, 3000", "M03, 3, 3250", "M04, 1, 2900", "M04, 2, 3900", "M04, 3, 1000"})
    void 묶음별_목표_글자_수가_명세와_같다(ReportPlan plan, int seq, int expected) {
        ReportSpec spec = ReportSpec.of(plan);

        assertThat(plan.chapterIds(seq).stream().mapToInt(id -> spec.chapter(id).targetLength()).sum())
                .isEqualTo(expected);
    }

    @Test
    void 별표가_있는_근거_키는_앞부분이_같으면_허용한다() {
        ChapterSpec spec = ReportSpec.of(ReportPlan.M02).chapter("C05"); // A.tg.*, A.stage, A.sal.*

        assertThat(spec.allowsEvidence("A.tg.재성")).isTrue();
        assertThat(spec.allowsEvidence("A.stage")).isTrue();
        assertThat(spec.allowsEvidence("A.tg.")).isFalse();
        assertThat(spec.allowsEvidence("B.tg.재성")).isFalse();
    }
}
