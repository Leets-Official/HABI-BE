package com.leets8th.habi.domain.report.validation;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import tools.jackson.databind.JsonNode;

// 앞에서 나온 문단이나 긴 문장이 다시 나오는지 확인. 장을 순서대로 넣어 사용
final class RepetitionFinder {

    private static final int MIN_PARAGRAPH = 20; // 짧은 말("천천히 해요")이 겹치는 것은 허용
    private static final int MIN_SENTENCE = 40;

    private final Set<String> paragraphs = new HashSet<>();
    private final Set<String> sentences = new HashSet<>();

    boolean isRepeated(JsonNode chapter) {
        boolean paragraph = addAll(ChapterText.paragraphs(chapter), MIN_PARAGRAPH, paragraphs);
        boolean sentence = addAll(ChapterText.sentences(chapter), MIN_SENTENCE, sentences);
        return paragraph || sentence;
    }

    private boolean addAll(List<String> texts, int minLength, Set<String> seen) {
        boolean repeated = false;
        for (String text : texts) {
            if (text.length() >= minLength && !seen.add(text)) {
                repeated = true;
            }
        }
        return repeated;
    }
}
