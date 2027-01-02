package com.leets8th.habi.domain.report.validation;

import static org.assertj.core.api.Assertions.assertThat;

import com.leets8th.habi.domain.report.client.FakeLlmClient;
import com.leets8th.habi.domain.report.client.LlmRequest;
import com.leets8th.habi.domain.report.enums.ReportPlan;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

class ReportValidatorTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final ReportValidator validator = new ReportValidator(jsonMapper);
    private final FakeLlmClient fakeLlmClient = new FakeLlmClient(jsonMapper);

    @ParameterizedTest
    @EnumSource(ReportPlan.class)
    void 기준에_맞는_리포트는_통과한다(ReportPlan plan) {
        assertThat(validator.validate(plan, generateAll(plan))).isEmpty();
    }

    @Test
    void 다른_묶음과_문단이_같으면_뒤의_묶음이_걸린다() {
        List<String> contents = generateAll(ReportPlan.M02);
        String paragraph = "\n새로운 일을 시작할 때 먼저 주변을 살펴보는 편이에요.";
        contents.set(0, appendToFirst(contents.get(0), paragraph));
        contents.set(2, appendToFirst(contents.get(2), paragraph));

        assertThat(validator.validate(ReportPlan.M02, contents)).get().satisfies(failure -> {
            assertThat(failure.seq()).isEqualTo(3);
            assertThat(failure.failure().rule()).isEqualTo(ValidationRule.REPETITION);
            assertThat(failure.failure().chapterId()).isEqualTo("C15");
        });
    }

    @Test
    void 장은_모두_최소를_넘어도_전체가_짧으면_걸린다() {
        ReportSpec spec = ReportSpec.of(ReportPlan.M02);
        List<String> contents = generateAll(ReportPlan.M02).stream()
                .map(content -> cutToMinimum(spec, content)).toList();

        assertThat(validator.validate(ReportPlan.M02, contents)).get()
                .extracting(failure -> failure.failure().rule()).isEqualTo(ValidationRule.LENGTH);
    }

    private List<String> generateAll(ReportPlan plan) {
        return new ArrayList<>(IntStream.rangeClosed(1, plan.getChunkCount())
                .mapToObj(seq -> fakeLlmClient.generate(
                        new LlmRequest(plan, seq, plan.chapterIds(seq), "{}", null)).content())
                .toList());
    }

    private String appendToFirst(String content, String text) {
        JsonNode root = jsonMapper.readTree(content);
        ObjectNode chapter = (ObjectNode) root.path("chapters").path(0);
        chapter.put("body", chapter.path("body").stringValue() + text);
        return jsonMapper.writeValueAsString(root);
    }

    private String cutToMinimum(ReportSpec spec, String content) {
        JsonNode root = jsonMapper.readTree(content);
        for (JsonNode chapter : root.path("chapters")) {
            int min = spec.chapter(chapter.path("chapterId").stringValue()).minLength();
            ((ObjectNode) chapter).put("body", chapter.path("body").stringValue().substring(0, min));
        }
        return jsonMapper.writeValueAsString(root);
    }
}
