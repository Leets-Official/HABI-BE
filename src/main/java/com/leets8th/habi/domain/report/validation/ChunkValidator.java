package com.leets8th.habi.domain.report.validation;

import com.leets8th.habi.domain.report.enums.ReportPlan;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// AI가 쓴 묶음 1개의 자동 검사 (FN-GEN-03). 통과하면 비어 있고, 걸리면 처음 걸린 이유 하나를 돌려줌
// TODO 분석값 형식이 정해지면, 근거 키가 그 주문의 분석값에 실제로 있는지도 확인
@Component
@RequiredArgsConstructor
public class ChunkValidator {

    private static final Pattern SCORE = Pattern.compile("[0-9]{2,}\\s*점");
    private static final Pattern TYPE_CODE = Pattern.compile("(?<![A-Za-z0-9])L(0[1-9]|1[0-2])(?![0-9])");
    private static final Pattern GANJI = Pattern.compile("[甲乙丙丁戊己庚辛壬癸子丑寅卯辰巳午未申酉戌亥]");
    private static final Pattern PLACEHOLDER = Pattern.compile("\\[\\[([^\\[\\]]*)]]");

    private final JsonMapper jsonMapper;

    public Optional<ValidationFailure> validate(ReportPlan plan, int seq, String content) {
        List<String> chapterIds = plan.chapterIds(seq);
        String firstId = chapterIds.getFirst();
        JsonNode chapters;
        try {
            chapters = jsonMapper.readTree(content).path("chapters");
        } catch (JacksonException | IllegalArgumentException e) {
            return fail(ValidationRule.FORMAT, firstId, "JSON 형식이 아님");
        }
        if (!idsOf(chapters).equals(chapterIds)) {
            return fail(ValidationRule.CHAPTER, firstId, "요청한 장만 순서대로 한 번씩 있어야 함");
        }

        ReportSpec spec = ReportSpec.of(plan);
        RepetitionFinder repetitionFinder = new RepetitionFinder();
        for (JsonNode chapter : chapters) {
            ChapterSpec chapterSpec = spec.chapter(chapter.path("chapterId").stringValue());
            Optional<ValidationFailure> failure = validateChapter(spec, chapterSpec, chapter);
            if (failure.isPresent()) {
                return failure;
            }
            if (repetitionFinder.isRepeated(chapter)) {
                return fail(ValidationRule.REPETITION, chapterSpec.chapterId(), "앞에 나온 문단이나 문장이 다시 나옴");
            }
        }
        return Optional.empty();
    }

    private Optional<ValidationFailure> validateChapter(ReportSpec spec, ChapterSpec chapterSpec, JsonNode chapter) {
        String id = chapterSpec.chapterId();
        for (String name : List.of("title", "summary", "body")) {
            if (!isFilledText(chapter.path(name))) {
                return fail(ValidationRule.FORMAT, id, name + "이 비어 있음");
            }
        }
        for (FieldRule field : chapterSpec.fields()) {
            if (!matches(field, chapter.path(field.name()))) {
                return fail(ValidationRule.FORMAT, id, field.name() + "의 개수나 칸이 맞지 않음");
            }
        }
        if (!hasAllowedEvidence(chapterSpec, chapter)) {
            return fail(ValidationRule.EVIDENCE, id, "허용된 근거 키만 1개 이상 적어야 함");
        }

        String all = String.join("\n", ChapterText.all(chapter));
        if (SCORE.matcher(all).find() || TYPE_CODE.matcher(all).find() || GANJI.matcher(all).find()) {
            return fail(ValidationRule.NUMBER, id, "점수, 유형 코드, 간지 한자를 직접 쓰면 안 됨");
        }
        if (!hasOnlyAllowedPlaceholders(spec, all)) {
            return fail(ValidationRule.PLACEHOLDER, id, "허용되지 않은 자리표시가 있음");
        }
        if (chapterSpec.fictionLabelRequired() && !all.contains("가상")) {
            return fail(ValidationRule.FICTION_LABEL, id, "가상 장면임을 밝혀야 함");
        }
        if (ChapterText.withoutBadExamples(chapter).stream().anyMatch(ForbiddenExpressions::containsIn)) {
            return fail(ValidationRule.FORBIDDEN, id, "단정하거나 겁을 주는 금지 표현이 있음");
        }
        if (ChapterText.length(chapter) < chapterSpec.minLength()) {
            return fail(ValidationRule.LENGTH, id, "%d자 이상이어야 함".formatted(chapterSpec.minLength()));
        }
        return Optional.empty();
    }

    private List<String> idsOf(JsonNode chapters) {
        List<String> ids = new ArrayList<>();
        for (JsonNode chapter : chapters) {
            JsonNode id = chapter.path("chapterId");
            ids.add(id.isString() ? id.stringValue() : "");
        }
        return ids;
    }

    private boolean matches(FieldRule rule, JsonNode field) {
        return switch (rule.type()) {
            case TEXT -> isFilledText(field);
            case OBJECT -> hasAllKeys(rule, field);
            case TEXTS -> hasValidSize(rule, field) && allMatch(field, this::isFilledText);
            case OBJECTS -> hasValidSize(rule, field)
                    && allMatch(field, item -> hasAllKeys(rule, item))
                    && hasFirstValues(rule, field);
        };
    }

    private boolean hasValidSize(FieldRule rule, JsonNode field) {
        return field.isArray() && field.size() >= rule.min() && field.size() <= rule.max();
    }

    private boolean allMatch(JsonNode array, Predicate<JsonNode> condition) {
        for (JsonNode item : array) {
            if (!condition.test(item)) {
                return false;
            }
        }
        return true;
    }

    private boolean hasAllKeys(FieldRule rule, JsonNode item) {
        return item.isObject() && rule.keys().stream().allMatch(key -> isFilled(item.path(key)));
    }

    // 예: 월별 운세는 1월부터 12월까지 순서대로 있어야 함
    private boolean hasFirstValues(FieldRule rule, JsonNode array) {
        for (int i = 0; i < rule.firstValues().size(); i++) {
            if (!rule.firstValues().get(i).equals(array.path(i).path(rule.keys().getFirst()).asString())) {
                return false;
            }
        }
        return true;
    }

    // 월별 운세처럼 안쪽 항목에도 근거 키가 있으면 함께 확인
    private boolean hasAllowedEvidence(ChapterSpec chapterSpec, JsonNode chapter) {
        JsonNode keys = chapter.path("evidenceKeys");
        if (!keys.isArray() || keys.isEmpty()) {
            return false;
        }
        return isAllowedEvidence(chapterSpec, keys) && chapterSpec.fields().stream()
                .filter(rule -> rule.type() == FieldRule.Type.OBJECTS)
                .allMatch(rule -> allMatch(chapter.path(rule.name()), item ->
                        !item.has("evidenceKeys") || isAllowedEvidence(chapterSpec, item.path("evidenceKeys"))));
    }

    private boolean isAllowedEvidence(ChapterSpec chapterSpec, JsonNode keys) {
        return keys.isArray()
                && allMatch(keys, key -> key.isString() && chapterSpec.allowsEvidence(key.stringValue()));
    }

    private boolean hasOnlyAllowedPlaceholders(ReportSpec spec, String text) {
        Matcher matcher = PLACEHOLDER.matcher(text);
        while (matcher.find()) {
            if (!spec.placeholders().contains(matcher.group(1))) {
                return false;
            }
        }
        // 짝이 맞지 않는 [[ 나 ]] 가 남으면 나중에 값으로 바꿀 수 없음
        String rest = matcher.replaceAll("");
        return !rest.contains("[[") && !rest.contains("]]");
    }

    private boolean isFilledText(JsonNode node) {
        return node.isString() && !node.stringValue().isBlank();
    }

    private boolean isFilled(JsonNode node) {
        return node.isNumber() || isFilledText(node);
    }

    private Optional<ValidationFailure> fail(ValidationRule rule, String chapterId, String reason) {
        return Optional.of(new ValidationFailure(rule, chapterId, reason));
    }
}
