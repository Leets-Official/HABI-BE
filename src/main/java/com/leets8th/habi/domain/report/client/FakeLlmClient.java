package com.leets8th.habi.domain.report.client;

import com.leets8th.habi.domain.report.validation.ChapterSpec;
import com.leets8th.habi.domain.report.validation.FieldRule;
import com.leets8th.habi.domain.report.validation.ReportSpec;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

// 자동 검사를 통과하는 고정 응답을 돌려주는 가짜 AI. 제공사가 정해지기 전까지 전체 흐름을 확인하는 데 사용
@Component
public class FakeLlmClient implements LlmClient {

    private static final int MANY_ITEMS = 3; // 최대 개수가 없는 목록에 넣을 개수

    private final JsonMapper jsonMapper;

    public FakeLlmClient(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    @Override
    public LlmResponse generate(LlmRequest request) {
        ReportSpec spec = ReportSpec.of(request.plan());
        ObjectNode root = jsonMapper.createObjectNode();
        ArrayNode chapters = root.putArray("chapters");
        for (String chapterId : request.chapterIds()) {
            writeChapter(chapters.addObject(), spec.chapter(chapterId));
        }
        return new LlmResponse(jsonMapper.writeValueAsString(root), 0, 0, BigDecimal.ZERO);
    }

    @Override
    public BigDecimal maxCostKrw(LlmRequest request) {
        return BigDecimal.ZERO;
    }

    @Override
    public String model() {
        return "fake";
    }

    private void writeChapter(ObjectNode chapter, ChapterSpec spec) {
        String id = spec.chapterId();
        chapter.put("chapterId", id);
        chapter.put("title", "가짜 제목 " + id);
        chapter.put("summary", "가짜 요약이에요.");
        chapter.put("body", body(spec));
        chapter.putArray("evidenceKeys").add(spec.evidence().getFirst().replace("*", "1"));
        spec.fields().forEach(field -> writeField(chapter, id, field));
    }

    // 같은 문장이 반복되지 않도록 장과 번호를 넣어 목표 글자 수까지 채움
    private String body(ChapterSpec spec) {
        StringBuilder body = new StringBuilder("개발용으로 만든 가상 본문이에요.");
        for (int i = 1; body.length() < spec.targetLength(); i++) {
            body.append(" %s 장의 %d번째 가짜 문장이에요.".formatted(spec.chapterId(), i));
        }
        return body.toString();
    }

    private void writeField(ObjectNode chapter, String id, FieldRule field) {
        int count = field.max() == Integer.MAX_VALUE ? MANY_ITEMS : field.max();
        switch (field.type()) {
            case TEXT -> chapter.put(field.name(), sample(id, field.name(), 1));
            case OBJECT -> writeKeys(chapter.putObject(field.name()), id, field, 1);
            case TEXTS -> {
                ArrayNode items = chapter.putArray(field.name());
                for (int i = 1; i <= count; i++) {
                    items.add(sample(id, field.name(), i));
                }
            }
            case OBJECTS -> {
                ArrayNode items = chapter.putArray(field.name());
                for (int i = 1; i <= count; i++) {
                    writeKeys(items.addObject(), id, field, i);
                }
            }
        }
    }

    private void writeKeys(ObjectNode item, String id, FieldRule field, int no) {
        for (String key : field.keys()) {
            item.put(key, sample(id, field.name() + "." + key, no));
        }
        if (!field.firstValues().isEmpty()) {
            item.put(field.keys().getFirst(), field.firstValues().get(no - 1));
        }
    }

    private String sample(String id, String name, int no) {
        return "%s %s %d번째 가짜 내용이에요.".formatted(id, name, no);
    }
}
