package com.leets8th.habi.domain.calc.service;

import com.leets8th.habi.domain.calc.enums.Badge;
import com.leets8th.habi.domain.calc.enums.Element;
import com.leets8th.habi.domain.saju.SajuChart;
import com.leets8th.habi.domain.saju.SajuPillar;
import com.leets8th.habi.global.error.ErrorStatus;
import com.leets8th.habi.global.error.GeneralException;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

// 미래 결산 배지를 고름 (콘텐츠 생성 통합 명세 04·09, HABI_F01_v1.0.1)
@Component
public class BadgeCalculator {

    private static final int MAX_BADGES = 2;

    // 지지(자~해)의 오행
    private static final Element[] BRANCH_ELEMENTS = {
            Element.WATER, Element.EARTH, Element.WOOD, Element.WOOD, Element.EARTH, Element.FIRE,
            Element.FIRE, Element.EARTH, Element.METAL, Element.METAL, Element.EARTH, Element.WATER
    };

    // 일지로 찾는 신살. 일지 번호를 4로 나눈 나머지가 같으면 같은 묶음 (순서대로 신자진, 사유축, 인오술, 해묘미)
    private static final String DOHWA = "유오묘자";
    private static final String YEOKMA = "인해신사";
    private static final String HWAGAE = "진축술미";
    private static final String JANGSEONG = "자유오묘";

    // 일간(갑~계)으로 찾는 귀인
    private static final String[] CHEONEUL = {"축미", "자신", "해유", "해유", "축미", "자신", "축미", "인오", "묘사", "묘사"};
    private static final String MUNCHANG = "사오신유신유해자인묘";

    // element: 단일 오행 집중일 때 가장 많은 오행. 다른 배지는 null
    public record Result(Badge badge, Element element) {
    }

    // base: 시간을 쓰지 않은 사주. 확정할 수 없는 기둥(null)은 빼고 계산
    public List<Result> calculate(SajuChart base) {
        // 시주가 있으면 시간에 따라 배지가 바뀌므로 거절. 일주는 항상 있어야 함
        if (base.hour() != null || base.day() == null) {
            throw new GeneralException(ErrorStatus.CALC_FAILED);
        }
        // 보통 날은 3개(6자), 절입일은 2개(4자), 입춘일은 1개(2자)
        List<SajuPillar> pillars = Stream.of(base.year(), base.month(), base.day())
                .filter(Objects::nonNull)
                .toList();

        int[] elementCounts = new int[Element.values().length];
        int yang = 0;
        for (SajuPillar pillar : pillars) {
            elementCounts[pillar.stem() / 2]++;
            elementCounts[BRANCH_ELEMENTS[pillar.branch()].ordinal()]++;
            yang += (pillar.stem() % 2 == 0 ? 1 : 0) + (pillar.branch() % 2 == 0 ? 1 : 0);
        }
        int yin = pillars.size() * 2 - yang;
        return select(elementCounts, yin, yang, findStars(base));
    }

    // 조건에 맞는 배지를 우선순위대로 최대 2개 고름
    // elementCounts: 목화토금수의 수, stars: 확인된 신살
    List<Result> select(int[] elementCounts, int yin, int yang, Set<Badge> stars) {
        int max = Arrays.stream(elementCounts).max().orElseThrow();
        long maxElements = Arrays.stream(elementCounts).filter(count -> count == max).count();

        Set<Badge> badges = EnumSet.noneOf(Badge.class);
        badges.addAll(stars);
        if (Arrays.stream(elementCounts).allMatch(count -> count > 0)) {
            badges.add(Badge.ALL_ELEMENTS);
        }
        if (maxElements == 1 && max * 2 >= yin + yang) {
            badges.add(Badge.SINGLE_ELEMENT);
        }
        if (maxElements == 2) {
            badges.add(Badge.DOUBLE_ELEMENTS);
        }
        if (yin == yang) {
            badges.add(Badge.YIN_YANG_BALANCE);
        }

        // EnumSet은 Badge에 적힌 순서대로 꺼냄
        return badges.stream()
                .limit(MAX_BADGES)
                .map(badge -> new Result(badge,
                        badge == Badge.SINGLE_ELEMENT ? mostElement(elementCounts, max) : null))
                .toList();
    }

    private Element mostElement(int[] elementCounts, int max) {
        return Arrays.stream(Element.values())
                .filter(element -> elementCounts[element.ordinal()] == max)
                .findFirst().orElseThrow();
    }

    // 사주에서 확인되는 신살을 모두 찾음
    Set<Badge> findStars(SajuChart base) {
        int group = base.day().branch() % 4;
        int dayStem = base.day().stem();
        // 도화~장성은 일지 자신을 빼고, 귀인은 일지까지 넣어서 찾음
        String otherBranches = branchName(base.year()) + branchName(base.month());
        String allBranches = otherBranches + branchName(base.day());

        Set<Badge> stars = EnumSet.noneOf(Badge.class);
        addIfFound(stars, Badge.DOHWA, otherBranches, DOHWA.substring(group, group + 1));
        addIfFound(stars, Badge.YEOKMA, otherBranches, YEOKMA.substring(group, group + 1));
        addIfFound(stars, Badge.HWAGAE, otherBranches, HWAGAE.substring(group, group + 1));
        addIfFound(stars, Badge.JANGSEONG, otherBranches, JANGSEONG.substring(group, group + 1));
        addIfFound(stars, Badge.CHEONEUL, allBranches, CHEONEUL[dayStem]);
        addIfFound(stars, Badge.MUNCHANG, allBranches, MUNCHANG.substring(dayStem, dayStem + 1));
        return stars;
    }

    // branches에 targets의 글자가 하나라도 있으면 추가
    private void addIfFound(Set<Badge> stars, Badge badge, String branches, String targets) {
        if (targets.chars().anyMatch(target -> branches.indexOf(target) >= 0)) {
            stars.add(badge);
        }
    }

    // 지지의 한글 이름 (예: 무인 → 인). 확정할 수 없는 기둥은 빈 글자
    private String branchName(SajuPillar pillar) {
        return pillar == null ? "" : pillar.koreanName().substring(1);
    }
}
