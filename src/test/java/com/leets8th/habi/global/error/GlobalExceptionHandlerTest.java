package com.leets8th.habi.global.error;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// Spring이 던지는 예외를 알맞은 상태 코드와 ErrorResponse로 바꾸는지 확인
class GlobalExceptionHandlerTest {

    @RestController
    static class TestController {

        @GetMapping("/number")
        String number(@RequestParam Long n) {
            return "ok";
        }

        @GetMapping("/positive")
        String positive(@RequestParam @Min(1) Long n) {
            return "ok";
        }

        @PostMapping("/body")
        String body(@Valid @RequestBody Request request) {
            return "ok";
        }

        @GetMapping("/boom")
        String boom() {
            throw new IllegalStateException("내부 정보가 담긴 메시지");
        }
    }

    record Request(@NotBlank String name) {
    }

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new TestController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void 숫자_자리에_글자가_오면_400() throws Exception {
        expectCode(mvc.perform(get("/number").param("n", "abc")), 400, "INVALID_INPUT");
    }

    @Test
    void 필수_파라미터가_없으면_400() throws Exception {
        expectCode(mvc.perform(get("/number")), 400, "INVALID_INPUT");
    }

    @Test
    void JSON이_깨져_있으면_400() throws Exception {
        expectCode(mvc.perform(post("/body").contentType(MediaType.APPLICATION_JSON).content("{broken")),
                400, "INVALID_INPUT");
    }

    @Test
    void Valid_검증에_실패하면_400() throws Exception {
        expectCode(mvc.perform(post("/body").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}")),
                400, "INVALID_INPUT");
    }

    @Test
    void 파라미터_검증에_실패하면_400() throws Exception {
        expectCode(mvc.perform(get("/positive").param("n", "0")), 400, "INVALID_INPUT");
    }

    @Test
    void 지원하지_않는_메서드면_405() throws Exception {
        expectCode(mvc.perform(post("/number")), 405, "METHOD_NOT_ALLOWED");
    }

    @Test
    void 예상하지_못한_오류는_500이고_내부_정보를_숨긴다() throws Exception {
        mvc.perform(get("/boom"))
                .andExpect(status().is(500))
                .andExpect(content().json(
                        "{\"code\":\"INTERNAL_SERVER_ERROR\",\"message\":\"서버에 문제가 발생했습니다.\"}",
                        JsonCompareMode.STRICT));
    }

    private void expectCode(ResultActions result, int httpStatus, String code) throws Exception {
        result.andExpect(status().is(httpStatus))
                .andExpect(content().json("{\"code\":\"" + code + "\"}", JsonCompareMode.LENIENT));
    }
}
