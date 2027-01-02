package com.leets8th.habi.domain.calc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.leets8th.habi.domain.calc.enums.Element;
import com.leets8th.habi.domain.calc.service.F01PhraseReader;
import com.leets8th.habi.domain.saju.SajuPillar;
import com.leets8th.habi.global.error.ErrorStatus;
import com.leets8th.habi.global.error.GeneralException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;

// 원고 문장은 공개 저장소에 올리면 안 되므로 여기에 옮겨 적지 않음
class F01PhraseReaderTest {

    // 실제 원고 확인. 원고 파일이 없는 환경에서는 건너뜀
    @Nested
    class 실제_원고 {

        private final ClassPathResource file = new ClassPathResource("private/f01-phrases.csv");
        private F01PhraseReader reader;

        @BeforeEach
        void setUp() {
            assumeTrue(file.exists(), "원고 파일이 없어 건너뜀");
            reader = new F01PhraseReader(file);
        }

        @ParameterizedTest
        @ValueSource(strings = {"갑", "을", "병", "정", "무", "기", "경", "신", "임", "계"})
        void 일간_10개의_문구가_모두_있다(String stem) {
            for (String field : new String[]{"한 줄 성향", "연간 테마", "인용문", "해설",
                    "키워드", "장면", "기회 한 줄", "핵심 키워드"}) {
                assertThat(reader.find("일간 " + stem, field)).as(field).isNotBlank();
            }
        }

        @Test
        void 일주_60개의_수식어가_모두_있다() {
            for (int i = 0; i < 60; i++) {
                String pillar = SajuPillar.fromIndex(i).koreanName();
                assertThat(reader.find("일주 " + pillar, "수식어")).as(pillar).isNotBlank();
            }
        }

        @ParameterizedTest
        @CsvSource({"목, WOOD", "화, FIRE", "토, EARTH", "금, METAL", "수, WATER"})
        void 오행_5개의_문구가_모두_있고_주목_시기가_Element와_같다(String name, Element element) {
            String conditionKey = "내 오행 " + name;

            for (String field : new String[]{"천적 제목", "천적 본문", "시기 표현"}) {
                assertThat(reader.find(conditionKey, field)).as(field).isNotBlank();
            }
            assertThat(reader.find(conditionKey, "주목 시기")).isEqualTo(element.getFocusPeriod());
        }

        @ParameterizedTest
        @ValueSource(strings = {"오행 풀세트", "단일 오행 집중", "최다 2개 공동", "음양 균등",
                "도화", "역마", "화개", "장성", "천을귀인", "문창귀인"})
        void 배지_10개의_문구가_모두_있다(String badge) {
            assertThat(reader.find("배지 " + badge, "배지 이름")).isNotBlank();
            assertThat(reader.find("배지 " + badge, "배지 한 줄")).isNotBlank();
        }
    }

    // 읽는 방법 확인. 지어낸 문구를 쓰므로 원고 파일이 없어도 실행됨
    @Nested
    class 읽는_방법 {

        @Test
        void 칸의_순서가_달라도_제목으로_찾는다() {
            assertThat(read("문구,필드,조건 키\n가짜 문구,인용문,일간 무").find("일간 무", "인용문"))
                    .isEqualTo("가짜 문구");
        }

        @Test
        void 맨_앞에_BOM이_있어도_첫_칸을_찾는다() {
            assertThat(read("\uFEFF조건 키,필드,문구\r\n일간 무,인용문,가짜 문구\r\n").find("일간 무", "인용문"))
                    .isEqualTo("가짜 문구");
        }

        @Test
        void 문구_안의_쉼표와_따옴표와_줄바꿈을_그대로_읽는다() {
            F01PhraseReader reader = read("조건 키,필드,문구\n일간 무,인용문,\"하나, \"\"둘\"\"\n셋\"\n일간 기,인용문,다음 줄");

            assertThat(reader.find("일간 무", "인용문")).isEqualTo("하나, \"둘\"\n셋");
            assertThat(reader.find("일간 기", "인용문")).isEqualTo("다음 줄");
        }

        @Test
        void 공통_문구는_읽지_않는다() {
            assertCalcFailed(read("조건 키,필드,문구\n공통,제목,가짜 문구"), "공통", "제목");
        }

        @Test
        void 파일이_없어도_만들_수_있고_찾을_때_CALC_FAILED를_낸다() {
            assertCalcFailed(new F01PhraseReader(new ClassPathResource("private/none.csv")), "일간 무", "인용문");
        }

        @Test
        void 필요한_칸이_없으면_찾을_때_CALC_FAILED를_낸다() {
            assertCalcFailed(read("조건 키,필드\n일간 무,인용문"), "일간 무", "인용문");
        }

        @Test
        void 없거나_빈_문구를_찾으면_CALC_FAILED를_낸다() {
            F01PhraseReader reader = read("조건 키,필드,문구\n일간 무,인용문,가짜 문구\n일간 무,해설,");

            assertCalcFailed(reader, "일간 무", "장면");
            assertCalcFailed(reader, "일간 갑", "인용문");
            assertCalcFailed(reader, "일간 무", "해설");
        }

        private F01PhraseReader read(String csv) {
            return new F01PhraseReader(new ByteArrayResource(csv.getBytes(StandardCharsets.UTF_8)));
        }

        private void assertCalcFailed(F01PhraseReader reader, String conditionKey, String field) {
            assertThatThrownBy(() -> reader.find(conditionKey, field))
                    .isInstanceOfSatisfying(GeneralException.class,
                            e -> assertThat(e.getErrorStatus()).isEqualTo(ErrorStatus.CALC_FAILED));
        }
    }
}
