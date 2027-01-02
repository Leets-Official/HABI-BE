package com.leets8th.habi.domain.calc;

import static org.assertj.core.api.Assertions.assertThat;

import com.leets8th.habi.domain.calc.enums.DayMaster;
import com.leets8th.habi.domain.calc.enums.Element;
import com.leets8th.habi.domain.saju.SajuPillar;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

// 기대값은 F01 API 명세의 표를 그대로 옮긴 것
class DayMasterTest {

    @ParameterizedTest(name = "{0}{1} → {3}({4}), {5}")
    @CsvSource({
            "갑, 목, WOOD, DEER, 사슴, SANG_GWAN",
            "을, 목, WOOD, RABBIT, 토끼, SIK_SIN",
            "병, 화, FIRE, LION, 사자, GEOP_JAE",
            "정, 화, FIRE, FOX, 여우, BI_GYEON",
            "무, 토, EARTH, BEAR, 곰, JEONG_IN",
            "기, 토, EARTH, CAPYBARA, 카피바라, PYEON_IN",
            "경, 금, METAL, WOLF, 늑대, JEONG_GWAN",
            "신, 금, METAL, CAT, 고양이, PYEON_GWAN",
            "임, 수, WATER, DOLPHIN, 돌고래, JEONG_JAE",
            "계, 수, WATER, OTTER, 수달, PYEON_JAE"
    })
    void 일간마다_오행과_캐릭터와_테마가_명세와_같다(String stem, String elementName, Element element,
                                        String animal, String animalName, String themeKey) {
        int checked = 0;
        // 60갑자 중 이 일간으로 시작하는 일주 6개를 모두 확인
        for (int i = 0; i < 60; i++) {
            SajuPillar dayPillar = SajuPillar.fromIndex(i);
            if (!dayPillar.koreanName().startsWith(stem)) {
                continue;
            }
            DayMaster dayMaster = DayMaster.from(dayPillar);

            assertThat(dayMaster.getKoreanName()).isEqualTo(stem);
            assertThat(dayMaster.getElement()).isEqualTo(element);
            assertThat(dayMaster.getElement().getKoreanName()).isEqualTo(elementName);
            assertThat(dayMaster.getAnimal()).isEqualTo(animal);
            assertThat(dayMaster.getAnimalName()).isEqualTo(animalName);
            assertThat(dayMaster.getThemeKey()).isEqualTo(themeKey);
            checked++;
        }
        assertThat(checked).isEqualTo(6);
    }

    @ParameterizedTest(name = "{0} → 천적 {1}, 주목 시기 {2}")
    @CsvSource({
            "WOOD, METAL, 8~9월",
            "FIRE, WATER, 10~11월",
            "EARTH, WOOD, 2~3월",
            "METAL, FIRE, 4~5월",
            "WATER, EARTH, 6~7월"
    })
    void 오행마다_천적과_주목_시기가_명세와_같다(Element mine, Element rival, String focusPeriod) {
        assertThat(mine.rival()).isEqualTo(rival);
        assertThat(mine.getFocusPeriod()).isEqualTo(focusPeriod);
    }

    @Test
    void 일간은_10개이고_오행은_5개다() {
        assertThat(DayMaster.values()).hasSize(10);
        assertThat(Element.values()).hasSize(5);
    }
}
