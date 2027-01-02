package com.leets8th.habi.domain.calc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.leets8th.habi.domain.calc.dto.response.F01Response;
import com.leets8th.habi.domain.calc.enums.Badge;
import com.leets8th.habi.domain.calc.enums.DayMaster;
import com.leets8th.habi.domain.calc.enums.Element;
import com.leets8th.habi.domain.calc.service.BadgeCalculator;
import com.leets8th.habi.domain.calc.service.F01CopyReader;
import com.leets8th.habi.domain.saju.SajuPillar;
import com.leets8th.habi.global.error.ErrorStatus;
import com.leets8th.habi.global.error.GeneralException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// 원고 문장은 공개 저장소에 올리면 안 되므로 여기에 옮겨 적지 않음
class F01CopyReaderTest {

    // 원고 파일이 없는 환경에서는 건너뜀
    @Nested
    class 실제_원고 {

        private final ClassPathResource file = new ClassPathResource("private/f01-by-day.json");
        private final ClassPathResource badgeFile = new ClassPathResource("private/f01-badges.json");
        private F01CopyReader reader;

        @BeforeEach
        void setUp() {
            assumeTrue(file.exists() && badgeFile.exists(), "원고 파일이 없어 건너뜀");
            reader = new F01CopyReader(file, badgeFile);
        }

        @Test
        void 일주_60개에_빈_값이_없고_별명이_모두_다르다() {
            Set<String> aliases = new HashSet<>();
            for (int i = 0; i < 60; i++) {
                String pillar = SajuPillar.fromIndex(i).koreanName();
                F01Response copy = reader.find(pillar);

                assertThat(copy.rival().element()).as(pillar).isNotNull();
                assertThat(new String[]{
                        copy.themeKey(),
                        copy.character().animal(), copy.character().alias(),
                        copy.character().trait(), copy.character().yearTheme(),
                        copy.phrase().quote(), copy.phrase().comment(),
                        copy.relationship().keyword(), copy.relationship().scene(),
                        copy.rival().title(), copy.rival().body(),
                        copy.opportunity().title(), copy.opportunity().focusPeriod(),
                        copy.opportunity().focusSeason()
                }).as(pillar).allSatisfy(value -> assertThat(value).isNotBlank());
                assertThat(copy.summary().keywords()).as(pillar).hasSize(3)
                        .allSatisfy(keyword -> assertThat(keyword).isNotBlank());
                aliases.add(copy.character().alias());
            }
            assertThat(aliases).hasSize(60);
        }

        @Test
        void 동물과_테마와_천적과_주목_시기가_DayMaster_Element와_같다() {
            for (int i = 0; i < 60; i++) {
                SajuPillar pillar = SajuPillar.fromIndex(i);
                DayMaster dayMaster = DayMaster.from(pillar);
                Element element = dayMaster.getElement();
                F01Response copy = reader.find(pillar.koreanName());

                assertThat(copy.character().animal()).as(pillar.koreanName()).isEqualTo(dayMaster.getAnimal());
                assertThat(copy.character().alias()).endsWith(" " + dayMaster.getAnimalName());
                assertThat(copy.themeKey()).as(pillar.koreanName()).isEqualTo(dayMaster.getThemeKey());
                assertThat(copy.rival().element()).as(pillar.koreanName()).isEqualTo(element.rival());
                assertThat(copy.opportunity().focusPeriod()).as(pillar.koreanName())
                        .isEqualTo(element.getFocusPeriod());
            }
        }

        @Test
        void 배지_10개의_이름과_설명이_모두_있고_오행별_이름이_다르다() {
            List<BadgeCalculator.Result> results = new ArrayList<>();
            for (Badge badge : Badge.values()) {
                if (badge != Badge.SINGLE_ELEMENT) {
                    results.add(new BadgeCalculator.Result(badge, null));
                }
            }
            for (Element element : Element.values()) {
                results.add(new BadgeCalculator.Result(Badge.SINGLE_ELEMENT, element));
            }

            List<F01Response.Badge> badges = reader.findBadges(results);

            assertThat(badges).hasSize(14).allSatisfy(badge -> {
                assertThat(badge.name()).isNotBlank().doesNotContain("{");
                assertThat(badge.description()).isNotBlank();
            });
            assertThat(badges).extracting(F01Response.Badge::name).doesNotHaveDuplicates();
        }

        @Test
        void 배지_순서가_원고의_우선순위와_같다() throws Exception {
            JsonNode copies = new JsonMapper().readTree(badgeFile.getContentAsByteArray());

            assertThat(copies.size()).isEqualTo(Badge.values().length);
            for (JsonNode copy : copies) {
                Badge badge = Badge.values()[copy.get("priority").asInt() - 1];
                assertThat(badge.getCondition()).isEqualTo(copy.get("condition").asString());
            }
        }
    }

    // 지어낸 원고를 쓰므로 원고 파일이 없어도 실행됨
    @Nested
    @ExtendWith(OutputCaptureExtension.class)
    class 읽는_방법 {

        private static final ClassPathResource MISSING = new ClassPathResource("private/없는-파일.json");

        @Test
        void 없는_일주는_다른_결과로_대신하지_않고_CALC_FAILED다() {
            F01CopyReader reader = read("{\"갑자\": {\"themeKey\": \"가짜\"}}");

            assertThat(reader.find("갑자").themeKey()).isEqualTo("가짜");
            assertCalcFailed(reader);
        }

        @Test
        void 파일이_없으면_경고만_남기고_찾을_때_CALC_FAILED다(CapturedOutput output) {
            F01CopyReader reader = new F01CopyReader(MISSING, MISSING);

            assertThat(output.getAll()).contains("WARN", "F01 원고 파일이 없습니다");
            assertCalcFailed(reader);
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"", "{", "[]", "{\"무인\": {\"rival\": {\"element\": \"없는 오행\"}}}"})
        void 파일이_잘못됐으면_경고만_남기고_찾을_때_CALC_FAILED다(String json, CapturedOutput output) {
            F01CopyReader reader = read(json);

            assertThat(output.getAll()).contains("WARN", "F01 원고 파일을 읽지 못했습니다");
            assertCalcFailed(reader);
        }

        // 배지가 없는 생일만 정상 응답하면 헷갈리므로 항상 오류
        @Test
        void 배지_파일이_없으면_고른_배지가_없어도_CALC_FAILED다(CapturedOutput output) {
            F01CopyReader reader = new F01CopyReader(toResource("{\"갑자\": {\"themeKey\": \"가짜\"}}"), MISSING);

            assertThat(output.getAll()).contains("WARN", "F01 원고 파일이 없습니다");
            assertThat(reader.find("갑자").themeKey()).isEqualTo("가짜");
            assertCalcFailed(() -> reader.findBadges(List.of()));
        }

        @Test
        void 원고에_없는_배지는_CALC_FAILED다() {
            F01CopyReader reader = new F01CopyReader(MISSING,
                    toResource("[{\"condition\": \"도화\", \"name\": \"가짜\", \"description\": \"가짜 설명\"}]"));

            assertThat(reader.findBadges(List.of(new BadgeCalculator.Result(Badge.DOHWA, null))))
                    .containsExactly(new F01Response.Badge("가짜", "가짜 설명"));
            assertCalcFailed(() -> reader.findBadges(List.of(new BadgeCalculator.Result(Badge.YEOKMA, null))));
        }

        private ByteArrayResource toResource(String json) {
            return new ByteArrayResource(json.getBytes(StandardCharsets.UTF_8));
        }

        private F01CopyReader read(String json) {
            return new F01CopyReader(toResource(json), MISSING);
        }

        private void assertCalcFailed(F01CopyReader reader) {
            assertCalcFailed(() -> reader.find("무인"));
        }

        private void assertCalcFailed(ThrowingCallable call) {
            assertThatThrownBy(call)
                    .isInstanceOfSatisfying(GeneralException.class,
                            e -> assertThat(e.getErrorStatus()).isEqualTo(ErrorStatus.CALC_FAILED));
        }
    }
}
