package com.leets8th.habi.domain.calc.service;

import com.leets8th.habi.global.error.ErrorStatus;
import com.leets8th.habi.global.error.GeneralException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

// F01 원고에서 문구를 찾음
// 원고는 공개 저장소에 올리지 않으므로 파일이 없을 수 있음. 없어도 서버는 켜지고, 문구를 찾을 때 오류를 냄
@Slf4j
@Component
public class F01PhraseReader {

    private static final String COMMON = "공통"; // FE가 넣는 문구라 읽지 않음

    private final Map<String, String> phrases;

    public F01PhraseReader(@Value("classpath:private/f01-phrases.csv") Resource file) {
        this.phrases = load(file);
    }

    // 예: find("일간 무", "인용문"), find("일주 무인", "수식어")
    public String find(String conditionKey, String field) {
        String phrase = phrases.get(toKey(conditionKey, field));
        if (phrase == null) {
            throw new GeneralException(ErrorStatus.CALC_FAILED);
        }
        return phrase;
    }

    private Map<String, String> load(Resource file) {
        if (!file.exists()) {
            log.warn("F01 원고 파일이 없습니다. src/main/resources/private/f01-phrases.csv를 확인해 주세요.");
            return Map.of();
        }
        try {
            return toPhrases(parse(file.getContentAsString(StandardCharsets.UTF_8)));
        } catch (IOException e) {
            log.warn("F01 원고 파일을 읽지 못했습니다.", e);
            return Map.of();
        }
    }

    private Map<String, String> toPhrases(List<List<String>> rows) {
        List<String> header = rows.getFirst();
        int conditionKey = header.indexOf("조건 키");
        int field = header.indexOf("필드");
        int phrase = header.indexOf("문구");
        if (conditionKey < 0 || field < 0 || phrase < 0) {
            log.warn("F01 원고 파일에 필요한 칸(조건 키, 필드, 문구)이 없습니다.");
            return Map.of();
        }

        Map<String, String> result = new HashMap<>();
        for (List<String> row : rows.subList(1, rows.size())) {
            // 칸이 모자란 줄(빈 줄 등)과 문구가 빈 줄은 없는 것으로 봄
            if (row.size() < header.size() || row.get(phrase).isBlank() || row.get(conditionKey).equals(COMMON)) {
                continue;
            }
            result.put(toKey(row.get(conditionKey), row.get(field)), row.get(phrase));
        }
        return result;
    }

    // 따옴표로 감싼 칸 안의 쉼표와 줄바꿈은 문구의 일부. 따옴표 안의 ""는 따옴표 한 개
    private List<List<String>> parse(String csv) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;

        // 파일 맨 앞의 BOM(보이지 않는 글자)은 건너뜀
        for (int i = csv.startsWith("\uFEFF") ? 1 : 0; i < csv.length(); i++) {
            char c = csv.charAt(i);
            if (c == '"') {
                if (quoted && i + 1 < csv.length() && csv.charAt(i + 1) == '"') {
                    cell.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (c == ',' && !quoted) {
                row.add(cell.toString());
                cell.setLength(0);
            } else if (c == '\n' && !quoted) {
                row.add(cell.toString());
                cell.setLength(0);
                rows.add(row);
                row = new ArrayList<>();
            } else if (c != '\r') {
                cell.append(c);
            }
        }
        row.add(cell.toString());
        rows.add(row);
        return rows;
    }

    private String toKey(String conditionKey, String field) {
        return conditionKey + "|" + field;
    }
}
