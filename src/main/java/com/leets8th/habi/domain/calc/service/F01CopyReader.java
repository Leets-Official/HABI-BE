package com.leets8th.habi.domain.calc.service;

import com.leets8th.habi.domain.calc.dto.response.F01Response;
import com.leets8th.habi.global.error.ErrorStatus;
import com.leets8th.habi.global.error.GeneralException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

// F01 원고에서 일주에 맞는 결과를 찾음
// 원고는 공개 저장소에 올리지 않으므로 파일이 없을 수 있음. 없어도 서버는 켜지고, 결과를 찾을 때 오류를 냄
@Slf4j
@Component
public class F01CopyReader {

    private final Map<String, F01Response> copies;

    public F01CopyReader(@Value("classpath:private/f01-by-day.json") Resource file) {
        this.copies = load(file);
    }

    // dayPillarName: 일주의 한글 이름 (예: 무인)
    // engineVersion과 badges는 원고에 없어서 null. F01Service가 채움
    public F01Response find(String dayPillarName) {
        F01Response copy = copies.get(dayPillarName);
        if (copy == null) {
            throw new GeneralException(ErrorStatus.CALC_FAILED);
        }
        return copy;
    }

    private Map<String, F01Response> load(Resource file) {
        if (!file.exists()) {
            log.warn("F01 원고 파일이 없습니다. src/main/resources/private/f01-by-day.json을 확인해 주세요.");
            return Map.of();
        }
        try (InputStream input = file.getInputStream()) {
            return new JsonMapper().readValue(input, new TypeReference<Map<String, F01Response>>() {
            });
        } catch (IOException | JacksonException e) {
            log.warn("F01 원고 파일을 읽지 못했습니다.", e);
            return Map.of();
        }
    }
}
