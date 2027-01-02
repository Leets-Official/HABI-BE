package com.leets8th.habi.domain.report.validation;

import java.util.List;

// 장마다 본문 외에 꼭 있어야 하는 필드의 모양 (프롬프트 설계 10절)
// keys: 객체에 있어야 하는 칸. firstValues: 목록이면 첫 번째 칸에 순서대로 들어가야 하는 값 (없으면 빈 목록)
public record FieldRule(String name, Type type, int min, int max, List<String> keys, List<String> firstValues) {

    public enum Type {
        TEXT,       // 문자열
        TEXTS,      // 문자열 목록
        OBJECT,     // 객체 1개
        OBJECTS     // 객체 목록
    }

    public static FieldRule text(String name) {
        return new FieldRule(name, Type.TEXT, 1, 1, List.of(), List.of());
    }

    public static FieldRule texts(String name, int min, int max) {
        return new FieldRule(name, Type.TEXTS, min, max, List.of(), List.of());
    }

    public static FieldRule object(String name, String... keys) {
        return new FieldRule(name, Type.OBJECT, 1, 1, List.of(keys), List.of());
    }

    public static FieldRule objects(String name, int min, int max, String... keys) {
        return new FieldRule(name, Type.OBJECTS, min, max, List.of(keys), List.of());
    }

    public FieldRule firstValues(String... values) {
        return new FieldRule(name, type, min, max, keys, List.of(values));
    }
}
