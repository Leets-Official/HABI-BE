package com.leets8th.habi.domain.calc.service;

import com.leets8th.habi.domain.calc.dto.response.F01Response;
import com.leets8th.habi.domain.calc.enums.Element;
import com.leets8th.habi.global.error.ErrorStatus;
import com.leets8th.habi.global.error.GeneralException;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

// F01 원고에서 일주에 맞는 결과와 배지 문구를 찾음
// 원고는 공개 저장소에 올리지 않으므로 파일이 없을 수 있음. 없어도 서버는 켜지고, 찾을 때 오류를 냄
@Slf4j
@Component
public class F01CopyReader {

    private final Map<String, F01Response> copies;
    private final List<BadgeCopy> badgeCopies;

    // labels: 단일 오행 집중에만 있는 오행별 이름
    private record BadgeCopy(String condition, String name, String description, Map<Element, String> labels) {
    }

    public F01CopyReader(@Value("classpath:private/f01-by-day.json") Resource copyFile,
                         @Value("classpath:private/f01-badges.json") Resource badgeFile) {
        this.copies = load(copyFile, new TypeReference<>() {
        }, Map.of());
        this.badgeCopies = load(badgeFile, new TypeReference<>() {
        }, List.of());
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

    // 고른 배지의 이름과 설명을 같은 순서로 찾음
    public List<F01Response.Badge> findBadges(List<BadgeCalculator.Result> results) {
        // 원고가 없으면 생일에 따라 되다 안 되다 하지 않도록, 배지가 없는 생일도 오류
        if (badgeCopies.isEmpty()) {
            throw new GeneralException(ErrorStatus.CALC_FAILED);
        }
        return results.stream().map(this::findBadge).toList();
    }

    private F01Response.Badge findBadge(BadgeCalculator.Result result) {
        BadgeCopy copy = badgeCopies.stream()
                .filter(badge -> result.badge().getCondition().equals(badge.condition()))
                .findFirst()
                .orElseThrow(() -> new GeneralException(ErrorStatus.CALC_FAILED));
        String name = result.element() == null ? copy.name() : copy.labels().get(result.element());
        return new F01Response.Badge(name, copy.description());
    }

    // 파일이 없거나 읽지 못하면 경고만 남기고 빈 값(empty)을 사용
    private <T> T load(Resource file, TypeReference<T> type, T empty) {
        if (!file.exists()) {
            log.warn("F01 원고 파일이 없습니다: {}", file.getDescription());
            return empty;
        }
        try (InputStream input = file.getInputStream()) {
            return new JsonMapper().readValue(input, type);
        } catch (IOException | JacksonException e) {
            log.warn("F01 원고 파일을 읽지 못했습니다: {}", file.getDescription(), e);
            return empty;
        }
    }
}
