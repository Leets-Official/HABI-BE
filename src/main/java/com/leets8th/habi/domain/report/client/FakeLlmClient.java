package com.leets8th.habi.domain.report.client;

import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

// 고정 응답을 돌려주는 가짜 AI. 제공사가 정해지기 전까지 전체 흐름을 확인하는 데 사용
@Component
public class FakeLlmClient implements LlmClient {

    private final JsonMapper jsonMapper;

    public FakeLlmClient(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    @Override
    public LlmResponse generate(LlmRequest request) {
        ObjectNode root = jsonMapper.createObjectNode();
        ArrayNode chapters = root.putArray("chapters");
        for (String chapterId : request.chapterIds()) {
            ObjectNode chapter = chapters.addObject();
            chapter.put("chapterId", chapterId);
            chapter.put("title", "가짜 제목 " + chapterId);
            chapter.put("summary", "가짜 요약이에요.");
            chapter.put("body", "개발용 가짜 본문이에요.");
            chapter.putArray("evidenceKeys");
        }
        return new LlmResponse(jsonMapper.writeValueAsString(root), 0, 0);
    }

    @Override
    public String model() {
        return "fake";
    }
}
