package com.leets8th.habi.domain.calc.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.leets8th.habi.domain.calc.enums.Badge;
import com.leets8th.habi.domain.saju.SajuChart;
import com.leets8th.habi.domain.saju.SajuPillar;
import com.leets8th.habi.global.error.ErrorStatus;
import com.leets8th.habi.global.error.GeneralException;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

// 배지 이름과 설명은 공개 저장소에 올리면 안 되므로 기대값은 condition으로 적음
// BadgeCalculator의 select를 직접 확인하려고 같은 패키지에 둠
class BadgeCalculatorTest {

    private final BadgeCalculator calculator = new BadgeCalculator();

    // HABI_F01_v1.0.1의 badge_tests.json 11건. 규칙만 보는 지어낸 값이라 실제로 없는 8자도 있음
    @ParameterizedTest(name = "목화토금수 {0}, 음 {1} 양 {2}, 신살 {3} → {4}")
    @CsvSource({
            "2 2 2 0 0, 4, 2, , ",
            "3 3 0 0 0, 4, 2, , 최다 2개 공동",
            "3 3 0 0 0, 3, 3, 도화, 최다 2개 공동/음양 균등",
            "4 1 1 1 1, 4, 4, 역마, 오행 풀세트/단일 오행 집중(WOOD)",
            "2 2 2 0 0, 4, 2, 장성/문창귀인/도화, 도화/장성",
            "2 2 1 1 0, 4, 2, , 최다 2개 공동",
            "4 0 2 1 1, 5, 3, , 단일 오행 집중(WOOD)",
            "1 4 0 2 1, 5, 3, , 단일 오행 집중(FIRE)",
            "1 1 4 0 2, 5, 3, , 단일 오행 집중(EARTH)",
            "2 1 1 4 0, 5, 3, , 단일 오행 집중(METAL)",
            "0 2 1 1 4, 5, 3, , 단일 오행 집중(WATER)"
    })
    void 배지_규칙_예시와_같다(String counts, int yin, int yang, String stars, String expected) {
        assertThat(select(counts, yin, yang, stars)).isEqualTo(split(expected));
    }

    // HABI_F01_v1.0.1의 basechart_tests.json 7건 중 6건. 나머지 1건(8자 거절)은 아래 테스트에서 확인
    @ParameterizedTest(name = "{0}: 목화토금수 {1}, 음 {2} 양 {3} → {4}")
    @CsvSource({
            "일반일, 2 2 2 0 0, 4, 2, ",
            "일반일, 3 1 1 1 0, 3, 3, 단일 오행 집중(WOOD)/음양 균등",
            "절입일, 1 1 1 1 0, 2, 2, 음양 균등",
            "절입일, 2 2 0 0 0, 2, 2, 최다 2개 공동/음양 균등",
            "입춘일, 0 0 2 0 0, 0, 2, 단일 오행 집중(EARTH)",
            "입춘일, 1 0 0 1 0, 2, 0, 최다 2개 공동"
    })
    void 기본_원국_예시와_같다(String day, String counts, int yin, int yang, String expected) {
        assertThat(select(counts, yin, yang, null)).isEqualTo(split(expected));
    }

    @Test
    void 시주까지_있는_8자는_거절한다() {
        SajuPillar hour = pillar("정사");

        assertCalcFailed(new SajuChart(pillar("병술"), pillar("경인"), pillar("무진"), hour));
        // 기둥이 빠져서 6자여도 시주가 있으면 거절
        assertCalcFailed(new SajuChart(pillar("병술"), null, pillar("무진"), hour));
    }

    // 기대값은 콘텐츠 생성 통합 명세의 표를 읽는 별도 계산기로 구한 것
    @ParameterizedTest(name = "{0} {1} {2} → {3}")
    @CsvSource({
            "경오, 을해, 갑진, 오행 풀세트",
            "병인, 갑오, 기묘, 단일 오행 집중(WOOD)",
            "경진, 병인, 정사, 단일 오행 집중(FIRE)",
            "병술, 무인, 정미, 단일 오행 집중(EARTH)",
            "임신, 을유, 신미, 단일 오행 집중(METAL)",
            "임자, 임진, 갑오, 단일 오행 집중(WATER)",
            "무신, 임진, 신사, 최다 2개 공동",
            "정해, , 갑진, 음양 균등",
            "갑자, 계묘, 병오, 도화",
            "을해, 기해, 을축, 역마",
            "무오, 병진, 경신, 화개",
            "을묘, 임자, 무진, 장성",
            "무신, 갑신, 을미, 천을귀인",
            "경진, 을묘, 기유, 문창귀인",
            // 배지 없음
            "기묘, 임술, 갑자, ",
            // 2000-01-21. 천을귀인도 맞지만 앞의 2개만 고름
            "기묘, 정축, 무인, 단일 오행 집중(EARTH)/도화",
            // 2000-02-04 (입춘일)
            ", , 임진, 최다 2개 공동",
            // 5개가 맞아도 앞의 2개만 고름
            "을축, 신유, 정사, 최다 2개 공동/화개"
    })
    void 사주로_배지를_고른다(String year, String month, String day, String expected) {
        assertThat(calculate(year, month, day)).isEqualTo(split(expected));
    }

    // 일지만 있으면 오행 배지가 1개뿐이라, 신살이 있으면 두 번째에 반드시 나옴
    @Test
    void 도화부터_장성은_일지에만_있으면_나오지_않는다() {
        for (int i = 0; i < 60; i++) {
            String day = SajuPillar.fromIndex(i).koreanName();
            assertThat(calculate(null, null, day)).as(day).doesNotContain("도화", "역마", "화개", "장성");
        }
    }

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource({
            "정해, 천을귀인", "계사, 천을귀인", "정유, 천을귀인", "계묘, 천을귀인",
            "병신, 문창귀인", "무신, 문창귀인", "기유, 문창귀인", "임인, 문창귀인"
    })
    void 귀인은_일지에만_있어도_나온다(String day, String expected) {
        assertThat(calculate(null, null, day)).containsExactly("최다 2개 공동", expected);
    }

    // 명세의 표 전체 확인. 일지마다 도화·역마·화개·장성의 지지가 차례로 연지에 올 때만 나와야 함
    @ParameterizedTest(name = "일지 {0} → {1}")
    @CsvSource({"신자진, 유인진자", "인오술, 묘신술오", "해묘미, 자사미묘", "사유축, 오해축유"})
    void 네_가지_신살이_명세의_표와_같다(String dayBranches, String targets) {
        List<Badge> stars = List.of(Badge.DOHWA, Badge.YEOKMA, Badge.HWAGAE, Badge.JANGSEONG);

        for (SajuPillar day : pillarsWithBranch(dayBranches)) {
            for (SajuPillar year : allPillars()) {
                for (int i = 0; i < stars.size(); i++) {
                    boolean expected = branch(year).equals(targets.substring(i, i + 1));
                    SajuChart chart = new SajuChart(year, null, day, null);
                    assertThat(calculator.findStars(chart).contains(stars.get(i)))
                            .as("%s년 %s일 %s", year.koreanName(), day.koreanName(), stars.get(i))
                            .isEqualTo(expected);
                }
            }
        }
    }

    @ParameterizedTest(name = "일간 {0} → 천을귀인 {1}, 문창귀인 {2}")
    @CsvSource({
            "갑, 축미, 사", "을, 자신, 오", "병, 해유, 신", "정, 해유, 유", "무, 축미, 신",
            "기, 자신, 유", "경, 축미, 해", "신, 인오, 자", "임, 묘사, 인", "계, 묘사, 묘"
    })
    void 두_귀인이_명세의_표와_같다(String dayStem, String cheoneul, String munchang) {
        for (SajuPillar day : allPillars()) {
            if (!day.koreanName().startsWith(dayStem)) {
                continue;
            }
            for (SajuPillar month : allPillars()) {
                Set<Badge> stars = calculator.findStars(new SajuChart(null, month, day, null));
                String as = month.koreanName() + "월 " + day.koreanName() + "일";

                assertThat(stars.contains(Badge.CHEONEUL)).as(as)
                        .isEqualTo(cheoneul.contains(branch(month)) || cheoneul.contains(branch(day)));
                assertThat(stars.contains(Badge.MUNCHANG)).as(as)
                        .isEqualTo(munchang.equals(branch(month)) || munchang.equals(branch(day)));
            }
        }
    }

    private List<String> select(String counts, int yin, int yang, String stars) {
        int[] elementCounts = Arrays.stream(counts.split(" ")).mapToInt(Integer::parseInt).toArray();
        Set<Badge> badges = EnumSet.noneOf(Badge.class);
        for (Badge badge : Badge.values()) {
            if (split(stars).contains(badge.getCondition())) {
                badges.add(badge);
            }
        }
        return toText(calculator.select(elementCounts, yin, yang, badges));
    }

    private List<String> calculate(String year, String month, String day) {
        return toText(calculator.calculate(new SajuChart(pillar(year), pillar(month), pillar(day), null)));
    }

    private void assertCalcFailed(SajuChart chart) {
        assertThatThrownBy(() -> calculator.calculate(chart))
                .isInstanceOfSatisfying(GeneralException.class,
                        e -> assertThat(e.getErrorStatus()).isEqualTo(ErrorStatus.CALC_FAILED));
    }

    // 예: 단일 오행 집중(EARTH), 도화
    private List<String> toText(List<BadgeCalculator.Result> results) {
        return results.stream()
                .map(result -> result.badge().getCondition()
                        + (result.element() == null ? "" : "(" + result.element() + ")"))
                .toList();
    }

    private List<String> split(String text) {
        return text == null ? List.of() : List.of(text.split("/"));
    }

    private List<SajuPillar> allPillars() {
        return IntStream.range(0, 60).mapToObj(SajuPillar::fromIndex).toList();
    }

    private List<SajuPillar> pillarsWithBranch(String branches) {
        return allPillars().stream().filter(pillar -> branches.contains(branch(pillar))).toList();
    }

    private String branch(SajuPillar pillar) {
        return pillar.koreanName().substring(1);
    }

    private SajuPillar pillar(String name) {
        return name == null ? null : allPillars().stream()
                .filter(pillar -> pillar.koreanName().equals(name))
                .findFirst().orElseThrow();
    }
}
