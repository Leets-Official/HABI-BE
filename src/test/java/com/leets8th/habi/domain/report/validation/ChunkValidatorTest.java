package com.leets8th.habi.domain.report.validation;

import static org.assertj.core.api.Assertions.assertThat;

import com.leets8th.habi.domain.report.client.FakeLlmClient;
import com.leets8th.habi.domain.report.client.LlmRequest;
import com.leets8th.habi.domain.report.enums.ReportPlan;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

// 통과하는 가짜 응답에서 한 곳만 바꿔, 검사마다 제대로 걸리는지 확인
class ChunkValidatorTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final ChunkValidator validator = new ChunkValidator(jsonMapper);
    private final FakeLlmClient fakeLlmClient = new FakeLlmClient(jsonMapper);

    @ParameterizedTest
    @EnumSource(ReportPlan.class)
    void 기준에_맞는_묶음은_통과한다(ReportPlan plan) {
        for (int seq = 1; seq <= plan.getChunkCount(); seq++) {
            assertThat(validator.validate(plan, seq, generate(plan, seq))).isEmpty();
        }
    }

    @Test
    void JSON이_아니면_걸린다() {
        assertThat(validator.validate(ReportPlan.M01, 1, "리포트입니다 {")).get()
                .extracting(ValidationFailure::rule).isEqualTo(ValidationRule.FORMAT);
    }

    @Test
    void 장이_빠지면_걸린다() {
        ObjectNode root = (ObjectNode) jsonMapper.readTree(generate(ReportPlan.M01, 1));
        ((ArrayNode) root.path("chapters")).remove(0);

        assertThat(validator.validate(ReportPlan.M01, 1, jsonMapper.writeValueAsString(root))).get()
                .extracting(ValidationFailure::rule).isEqualTo(ValidationRule.CHAPTER);
    }

    @Test
    void 본문이_비어_있으면_걸린다() {
        assertRule(ReportPlan.M01, 1, "C03", chapter -> chapter.put("body", " "), ValidationRule.FORMAT);
    }

    @Test
    void 세_줄_요약이_세_개가_아니면_걸린다() {
        assertRule(ReportPlan.M01, 1, "C01",
                chapter -> ((ArrayNode) chapter.path("summary3")).remove(0), ValidationRule.FORMAT);
    }

    @Test
    void 월별_운세의_순서가_다르면_걸린다() {
        assertRule(ReportPlan.M01, 2, "C09",
                chapter -> ((ObjectNode) chapter.path("months").path(0)).put("month", 2), ValidationRule.FORMAT);
    }

    @Test
    void 월을_숫자로_적어도_통과한다() {
        assertPass(ReportPlan.M01, 2, "C09",
                chapter -> ((ObjectNode) chapter.path("months").path(0)).put("month", 1));
    }

    @Test
    void 상황_카드에_멈출_기준이_없으면_걸린다() {
        assertRule(ReportPlan.M04, 2, "C09",
                chapter -> ((ObjectNode) chapter.path("scenario")).put("boundary", ""), ValidationRule.FORMAT);
    }

    @Test
    void 허용되지_않은_근거_키를_쓰면_걸린다() {
        // 그 사람 사용설명서에는 구매자(A)의 근거를 쓸 수 없음
        assertRule(ReportPlan.M04, 1, "C02",
                chapter -> chapter.putArray("evidenceKeys").add("A.dm"), ValidationRule.EVIDENCE);
        assertRule(ReportPlan.M01, 1, "C03", chapter -> chapter.putArray("evidenceKeys"), ValidationRule.EVIDENCE);
    }

    @Test
    void 월별_운세_안쪽의_근거_키도_확인한다() {
        assertRule(ReportPlan.M01, 2, "C09",
                chapter -> ((ObjectNode) chapter.path("months").path(0)).putArray("evidenceKeys").add("A.dm"),
                ValidationRule.EVIDENCE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"총점은 78점이에요.", "L07 유형이에요.", "甲의 기운이에요."})
    void 숫자와_간지를_직접_쓰면_걸린다(String text) {
        assertRule(ReportPlan.M03, 1, "C02", append(text), ValidationRule.NUMBER);
    }

    @ParameterizedTest
    @ValueSource(strings = {"[[C]]님", "[[R.score]]점", "[[A 님"})
    void 허용되지_않은_자리표시가_있으면_걸린다(String text) {
        assertRule(ReportPlan.M03, 1, "C02", append(text), ValidationRule.PLACEHOLDER);
    }

    @Test
    void 상품마다_허용된_자리표시만_쓸_수_있다() {
        assertPass(ReportPlan.M03, 1, "C02", append("[[A]]와 [[B]]는 [[R.total]]점이에요."));
        assertRule(ReportPlan.M04, 1, "C02", append("[[R.total]]점이에요."), ValidationRule.PLACEHOLDER);
    }

    @Test
    void 가상_대화에_가상_표시가_없으면_걸린다() {
        assertRule(ReportPlan.M03, 3, "C13",
                chapter -> chapter.put("body", chapter.path("body").stringValue().replace("가상", "개발용")),
                ValidationRule.FICTION_LABEL);
    }

    @ParameterizedTest
    @ValueSource(strings = {"올해 병에 걸려요.", "반드시 시험에 합격할 거예요.", "고백하면 성공해요.",
            "두 사람은 나쁜 궁합이에요.", "안 보면 후회해요."})
    void 단정하는_금지_표현이_있으면_걸린다(String text) {
        assertRule(ReportPlan.M02, 1, "C03", append(text), ValidationRule.FORBIDDEN);
    }

    @ParameterizedTest
    @ValueSource(strings = {"무리하면 병에 걸릴 수 있어요.", "반드시 쉬는 날을 정해 보세요.",
            "나쁜 궁합이 아니에요.", "간단명료하게 말해 보세요."})
    void 가능성과_제안은_금지_표현이_아니다(String text) {
        assertPass(ReportPlan.M02, 1, "C03", append(text));
    }

    @Test
    void 피할_표현에_적은_나쁜_예는_걸리지_않는다() {
        assertPass(ReportPlan.M04, 2, "C09",
                chapter -> ((ObjectNode) chapter.path("scenario")).put("avoid", "안 보면 후회할걸?"));
    }

    @Test
    void 본문이_너무_짧으면_걸린다() {
        assertRule(ReportPlan.M02, 1, "C03", chapter -> chapter.put("body", "짧은 본문이에요."), ValidationRule.LENGTH);
    }

    @Test
    void 같은_문단이_두_장에_나오면_걸린다() {
        ObjectNode root = (ObjectNode) jsonMapper.readTree(generate(ReportPlan.M02, 1));
        String paragraph = "\n새로운 일을 시작할 때 먼저 주변을 살펴보는 편이에요.";
        append(paragraph).accept(find(root, "C03"));
        append(paragraph).accept(find(root, "C05"));

        assertThat(validator.validate(ReportPlan.M02, 1, jsonMapper.writeValueAsString(root))).get()
                .isEqualTo(new ValidationFailure(
                        ValidationRule.REPETITION, "C05", "앞에 나온 문단이나 문장이 다시 나옴"));
    }

    private void assertRule(ReportPlan plan, int seq, String chapterId, Consumer<ObjectNode> change,
                            ValidationRule expected) {
        assertThat(validator.validate(plan, seq, changed(plan, seq, chapterId, change))).get()
                .satisfies(failure -> {
                    assertThat(failure.rule()).isEqualTo(expected);
                    assertThat(failure.chapterId()).isEqualTo(chapterId);
                });
    }

    private void assertPass(ReportPlan plan, int seq, String chapterId, Consumer<ObjectNode> change) {
        assertThat(validator.validate(plan, seq, changed(plan, seq, chapterId, change))).isEmpty();
    }

    private String changed(ReportPlan plan, int seq, String chapterId, Consumer<ObjectNode> change) {
        ObjectNode root = (ObjectNode) jsonMapper.readTree(generate(plan, seq));
        change.accept(find(root, chapterId));
        return jsonMapper.writeValueAsString(root);
    }

    private ObjectNode find(ObjectNode root, String chapterId) {
        for (JsonNode chapter : root.path("chapters")) {
            if (chapterId.equals(chapter.path("chapterId").stringValue())) {
                return (ObjectNode) chapter;
            }
        }
        throw new IllegalArgumentException(chapterId);
    }

    private Consumer<ObjectNode> append(String text) {
        return chapter -> chapter.put("body", chapter.path("body").stringValue() + " " + text);
    }

    private String generate(ReportPlan plan, int seq) {
        return fakeLlmClient.generate(new LlmRequest(plan, seq, plan.chapterIds(seq), "{}", null)).content();
    }
}
