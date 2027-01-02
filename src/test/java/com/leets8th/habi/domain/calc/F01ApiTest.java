package com.leets8th.habi.domain.calc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.leets8th.habi.domain.calc.controller.CalcController;
import com.leets8th.habi.domain.calc.service.F01CopyReader;
import com.leets8th.habi.domain.calc.service.F01Service;
import com.leets8th.habi.domain.saju.SajuCalculator;
import com.leets8th.habi.domain.saju.SajuPillar;
import com.leets8th.habi.global.config.SecurityConfig;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

// 요청부터 응답까지 확인 (DB 없이 실행)
// 원고 문장은 공개 저장소에 올리면 안 되므로 여기에 옮겨 적지 않음
@WebMvcTest(controllers = CalcController.class)
@Import({SecurityConfig.class, F01Service.class, F01ApiTest.SajuConfig.class})
class F01ApiTest {

    private static final String BIRTH = "2000-01-21"; // 무인일

    @Autowired
    private MockMvc mvc;

    // 지어낸 원고로 확인하므로 원고 파일이 없어도 실행됨
    @Nested
    @Import(FakeCopyConfig.class)
    @ExtendWith(OutputCaptureExtension.class)
    class 지어낸_원고 {

        @Test
        void 정상_응답은_명세와_모양이_같고_다른_값이_없다() throws Exception {
            call(body(BIRTH, "SOLAR", false, null, null))
                    .andExpect(status().isOk())
                    .andExpect(content().json("""
                            {
                              "engineVersion": "SAJU-1.0.0",
                              "themeKey": "themeKey 14",
                              "character": {
                                "animal": "animal 14",
                                "alias": "alias 14",
                                "trait": "trait 14",
                                "yearTheme": "yearTheme 14"
                              },
                              "phrase": {
                                "quote": "quote 14",
                                "comment": "comment 14"
                              },
                              "relationship": {
                                "keyword": "keyword 14",
                                "scene": "scene 14"
                              },
                              "rival": {
                                "element": "WOOD",
                                "title": "rivalTitle 14",
                                "body": "body 14"
                              },
                              "opportunity": {
                                "title": "opportunityTitle 14",
                                "focusPeriod": "focusPeriod 14",
                                "focusSeason": "focusSeason 14"
                              },
                              "summary": {
                                "keywords": ["하나 14", "둘 14", "셋 14"],
                                "badges": []
                              }
                            }
                            """, JsonCompareMode.STRICT));
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"00:00", "12:30", "23:00", "23:59"})
        void 시간을_바꿔도_결과가_같다(String time) throws Exception {
            assertThat(success(body(BIRTH, "SOLAR", false, time, null)))
                    .isEqualTo(success(body(BIRTH, "SOLAR", false, null, null)));
        }

        // 2000-02-04는 입춘이라 시간에 따라 연주와 월주가 바뀌는 날
        @Test
        void 입춘에도_시간을_바꿔도_결과가_같다() throws Exception {
            String expected = success(body("2000-02-04", "SOLAR", false, null, null));

            assertThat(success(body("2000-02-04", "SOLAR", false, "00:00", null))).isEqualTo(expected);
            assertThat(success(body("2000-02-04", "SOLAR", false, "23:59", null))).isEqualTo(expected);
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"INTJ", "ESFP", "EN", "ABCD", ""})
        void MBTI가_바뀌거나_잘못돼도_결과가_같다(String mbti) throws Exception {
            assertThat(success(body(BIRTH, "SOLAR", false, null, mbti)))
                    .isEqualTo(success(body(BIRTH, "SOLAR", false, null, null)));
        }

        @Test
        void 시간과_MBTI는_아예_보내지_않아도_된다() throws Exception {
            assertThat(success("""
                    {"birthDate": "2000-01-21", "calendarType": "SOLAR", "leapMonth": false}"""))
                    .isEqualTo(success(body(BIRTH, "SOLAR", false, null, null)));
        }

        // 1,000건을 따로 실행하면 오래 걸려서 한 테스트 안에서 모두 확인
        @Test
        void 음력_생일은_같은_날의_양력_생일과_결과가_같다() throws Exception {
            List<String> rows = new ClassPathResource("saju/conversion_cases_1000.csv")
                    .getContentAsString(StandardCharsets.UTF_8).lines().skip(1).toList();
            assertThat(rows).hasSize(1000);

            for (String row : rows) {
                // 번호, 양력, 음력, 윤달, 일주, 출처
                String[] cells = row.split(",");
                String result = success(body(cells[2], "LUNAR", Boolean.parseBoolean(cells[3]), null, null));

                assertThat(result).as(row).isEqualTo(success(body(cells[1], "SOLAR", false, null, null)));
                assertThat(JsonPath.<String>read(result, "$.character.alias")).as(row)
                        .isEqualTo("alias " + indexOf(cells[4]));
            }
        }

        @ParameterizedTest(name = "{0} {1} 윤달 {2} {3} → {4}")
        @CsvSource({
                "2001-02-29, SOLAR, false, , INVALID_DATE",
                "2000-1-1, SOLAR, false, , INVALID_DATE",
                "'', SOLAR, false, , INVALID_DATE",
                "2009-02-31, LUNAR, false, , INVALID_DATE",
                "1949-12-31, SOLAR, false, , OUT_OF_RANGE",
                "1949-11-12, LUNAR, false, , OUT_OF_RANGE",
                "2000-01-21, SOLAR, true, , INVALID_LEAP_MONTH",
                "2000-01-21, LUNAR, true, , INVALID_LEAP_MONTH",
                "2000-01-21, SOLAR, false, 24:00, INVALID_TIME",
                "2000-01-21, SOLAR, false, '', INVALID_TIME",
                "1988-05-08, SOLAR, false, 02:30, BIRTH_TIME_GAP",
                "1988-10-09, SOLAR, false, 02:30, BIRTH_TIME_OVERLAP"
        })
        void 잘못된_생일과_시간은_서로_다른_코드로_거절한다(String date, String calendarType, boolean leapMonth,
                                            String time, String code) throws Exception {
            call(body(date, calendarType, leapMonth, time, null))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(code));
        }

        @Test
        void 한국_기준_오늘은_되고_내일은_안_된다() throws Exception {
            LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));

            call(body(today.toString(), "SOLAR", false, null, null)).andExpect(status().isOk());
            call(body(today.plusDays(1).toString(), "SOLAR", false, null, null))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("OUT_OF_RANGE"));
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {
                "{\"calendarType\": \"SOLAR\", \"leapMonth\": false}",
                "{\"birthDate\": \"2000-01-21\", \"leapMonth\": false}",
                "{\"birthDate\": \"2000-01-21\", \"calendarType\": \"SOLAR\"}",
                "{\"birthDate\": \"2000-01-21\", \"calendarType\": \"SOLAR\", \"leapMonth\": null}",
                "{\"birthDate\": \"2000-01-21\", \"calendarType\": \"MOON\", \"leapMonth\": false}",
                "{\"birthDate\": \"2000-01-21\", \"calendarType\": \"\", \"leapMonth\": false}",
                "{}",
                "{"
        })
        void 필수_값이_없거나_형식이_잘못되면_INVALID_INPUT이다(String json) throws Exception {
            call(json)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }

        @Test
        void 생일을_로그에_남기지_않는다(CapturedOutput output) throws Exception {
            call(body("1987-06-05", "SOLAR", false, "04:32", null)).andExpect(status().isOk());
            call(body("1987-06-31", "SOLAR", false, "04:32", null)).andExpect(status().isBadRequest());
            call("{\"birthDate\": \"1987-06-05\", \"calendarType\": \"SOLAR\"}").andExpect(status().isBadRequest());

            assertThat(output.getAll()).doesNotContain("1987-06", "04:32");
        }
    }

    // 원고 파일이 없는 환경에서는 건너뜀
    @Nested
    @Import(F01CopyReader.class)
    class 실제_원고 {

        private final ClassPathResource file = new ClassPathResource("private/f01-by-day.json");

        @Test
        void 일주_60개_모두_응답이_원고와_같다() throws Exception {
            assumeTrue(file.exists(), "원고 파일이 없어 건너뜀");
            JsonNode copies = new JsonMapper().readTree(file.getContentAsByteArray());
            // 2000-01-07이 갑자일이라 그날부터 60일이면 60갑자가 한 번씩 나옴
            LocalDate gapja = LocalDate.of(2000, 1, 7);

            for (int i = 0; i < 60; i++) {
                // 원고에 서버가 채우는 값 2개만 더한 것과 응답 전체가 같아야 함
                ObjectNode expected = (ObjectNode) copies.get(SajuPillar.fromIndex(i).koreanName());
                expected.put("engineVersion", "SAJU-1.0.0");
                ((ObjectNode) expected.get("summary")).putArray("badges");

                call(body(gapja.plusDays(i).toString(), "SOLAR", false, null, null))
                        .andExpect(status().isOk())
                        .andExpect(content().json(expected.toString(), JsonCompareMode.STRICT));
            }
        }
    }

    // 원고 파일이 없어도 서버는 켜지고, 호출하면 오류를 냄
    @Nested
    @Import(MissingCopyConfig.class)
    class 원고_없음 {

        @Test
        void 원고가_없으면_CALC_FAILED다() throws Exception {
            call(body(BIRTH, "SOLAR", false, null, null))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("CALC_FAILED"));
        }
    }

    private ResultActions call(String json) throws Exception {
        return mvc.perform(post("/api/calc/f01").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private String success(String json) throws Exception {
        return call(json).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private static String body(String date, String calendarType, boolean leapMonth, String time, String mbti) {
        return """
                {"birthDate": "%s", "calendarType": "%s", "leapMonth": %s, "birthTime": %s, "mbti": %s}"""
                .formatted(date, calendarType, leapMonth, quote(time), quote(mbti));
    }

    private static String quote(String value) {
        return value == null ? "null" : "\"" + value + "\"";
    }

    // 일주 한글 이름의 60갑자 번호
    private static int indexOf(String dayPillar) {
        return IntStream.range(0, 60)
                .filter(i -> SajuPillar.fromIndex(i).koreanName().equals(dayPillar))
                .findFirst().orElseThrow();
    }

    // 실제 만세력을 그대로 사용
    @TestConfiguration
    @ComponentScan(basePackageClasses = SajuCalculator.class)
    static class SajuConfig {
    }

    // 아래 둘은 @TestConfiguration을 붙이면 모든 테스트에 한꺼번에 등록되므로 붙이지 않고 @Import로만 사용
    // 값마다 60갑자 번호를 붙여서 어느 일주의 어느 항목인지 알 수 있는 원고. 예: 무인(14번)의 별명은 "alias 14"
    static class FakeCopyConfig {

        @Bean
        F01CopyReader fakeCopyReader() {
            String json = IntStream.range(0, 60)
                    .mapToObj(i -> "\"" + SajuPillar.fromIndex(i).koreanName() + "\": " + copy(i))
                    .collect(Collectors.joining(",", "{", "}"));
            return new F01CopyReader(new ByteArrayResource(json.getBytes(StandardCharsets.UTF_8)));
        }

        private String copy(int index) {
            return """
                    {
                      "themeKey": "themeKey #",
                      "character": {
                        "animal": "animal #", "alias": "alias #", "trait": "trait #", "yearTheme": "yearTheme #"
                      },
                      "phrase": {"quote": "quote #", "comment": "comment #"},
                      "relationship": {"keyword": "keyword #", "scene": "scene #"},
                      "rival": {"element": "WOOD", "title": "rivalTitle #", "body": "body #"},
                      "opportunity": {
                        "title": "opportunityTitle #", "focusPeriod": "focusPeriod #", "focusSeason": "focusSeason #"
                      },
                      "summary": {"keywords": ["하나 #", "둘 #", "셋 #"]}
                    }""".replace("#", String.valueOf(index));
        }
    }

    static class MissingCopyConfig {

        @Bean
        F01CopyReader missingCopyReader() {
            return new F01CopyReader(new ClassPathResource("private/없는-파일.json"));
        }
    }
}
