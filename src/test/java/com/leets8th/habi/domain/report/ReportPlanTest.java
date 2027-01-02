package com.leets8th.habi.domain.report;

import static org.assertj.core.api.Assertions.assertThat;

import com.leets8th.habi.domain.report.enums.ReportPlan;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ReportPlanTest {

    @ParameterizedTest
    @CsvSource({"M01, 2, 12", "M02, 3, 16", "M03, 3, 16", "M04, 3, 14"})
    void 묶음을_합치면_모든_장이_한_번씩_순서대로_나온다(ReportPlan plan, int chunkCount, int chapterCount) {
        List<String> chapterIds = IntStream.rangeClosed(1, plan.getChunkCount())
                .mapToObj(plan::chapterIds).flatMap(List::stream).toList();

        assertThat(plan.getChunkCount()).isEqualTo(chunkCount);
        assertThat(chapterIds).isEqualTo(
                IntStream.rangeClosed(1, chapterCount).mapToObj("C%02d"::formatted).toList());
    }

    @Test
    void 신년운세의_두_번째_묶음은_9장부터_12장이다() {
        assertThat(ReportPlan.M01.chapterIds(2)).containsExactly("C09", "C10", "C11", "C12");
    }
}
