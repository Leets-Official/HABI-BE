package com.leets8th.habi.domain.report.validation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import tools.jackson.databind.JsonNode;

// 장에서 화면에 보이는 글을 꺼냄
final class ChapterText {

    // 글이 아니라 번호, 구분값, 근거인 칸
    private static final Set<String> NOT_TEXT =
            Set.of("chapterId", "evidenceKeys", "key", "month", "year", "speaker", "field");

    private ChapterText() {
    }

    // 제목과 요약까지 포함한 모든 글
    static List<String> all(JsonNode chapter) {
        return collect(chapter, Set.of());
    }

    // 글자 수를 셀 본문. 제목과 한 줄 요약은 제외
    static List<String> body(JsonNode chapter) {
        return collect(chapter, Set.of("title", "summary"));
    }

    // '피할 표현'은 나쁜 예를 보여 주는 칸이라 금지 표현 검사에서 제외
    static List<String> withoutBadExamples(JsonNode chapter) {
        return collect(chapter, Set.of("avoid", "avoids"));
    }

    static int length(JsonNode chapter) {
        return body(chapter).stream().mapToInt(text -> text.strip().length()).sum();
    }

    static List<String> paragraphs(JsonNode chapter) {
        return body(chapter).stream()
                .flatMap(text -> Arrays.stream(text.split("\\R")))
                .map(String::strip)
                .toList();
    }

    static List<String> sentences(JsonNode chapter) {
        return paragraphs(chapter).stream()
                .flatMap(text -> Arrays.stream(text.split("(?<=[.!?])\\s+")))
                .map(String::strip)
                .toList();
    }

    private static List<String> collect(JsonNode node, Set<String> excluded) {
        List<String> texts = new ArrayList<>();
        collect(node, excluded, texts);
        return texts;
    }

    private static void collect(JsonNode node, Set<String> excluded, List<String> texts) {
        if (node.isString()) {
            texts.add(node.stringValue());
        } else if (node.isArray()) {
            for (JsonNode child : node) {
                collect(child, excluded, texts);
            }
        } else if (node.isObject()) {
            for (Map.Entry<String, JsonNode> entry : node.properties()) {
                if (!NOT_TEXT.contains(entry.getKey()) && !excluded.contains(entry.getKey())) {
                    collect(entry.getValue(), excluded, texts);
                }
            }
        }
    }
}
