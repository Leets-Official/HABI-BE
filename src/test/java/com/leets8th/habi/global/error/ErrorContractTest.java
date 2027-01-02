package com.leets8th.habi.global.error;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

// API 명세의 오류 응답과 실제 응답이 같은지 확인. 명세에 오류가 추가되면 아래 표에 한 줄 추가
class ErrorContractTest {

    @RestController
    static class TestController {

        @GetMapping("/throw/{name}")
        String throwError(@PathVariable String name) {
            throw new GeneralException(ErrorStatus.valueOf(name));
        }
    }

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new TestController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    // 명세: 상태 코드 | code | message
    @ParameterizedTest(name = "{1}")
    @CsvSource(delimiter = '|', value = {
            "401|AUTH_REQUIRED|로그인이 필요합니다.",
            "401|KAKAO_LOGIN_FAILED|카카오 로그인에 실패했습니다. 다시 로그인해 주세요.",
            "503|KAKAO_UNAVAILABLE|카카오 로그인을 잠시 사용할 수 없습니다.",
            "400|TERMS_REQUIRED|필수 약관과 만 14세 이상 확인이 필요합니다.",
            "400|INVALID_DATE|날짜가 올바르지 않습니다.",
            "400|OUT_OF_RANGE|입력할 수 있는 날짜 범위가 아닙니다.",
            "400|INVALID_LEAP_MONTH|입력한 달에는 윤달이 없어요. 평달인지 확인해 주세요.",
            "400|INVALID_TIME|출생시간이 올바르지 않습니다.",
            "400|BIRTH_TIME_GAP|해당 날짜에는 표준시 변경으로 입력한 시간이 존재하지 않아요.",
            "400|BIRTH_TIME_OVERLAP|당시 표준시 변경으로 같은 시간이 두 번 존재해요.",
            "500|CALC_FAILED|계산에 실패했습니다."
    })
    void 명세의_오류를_명세_형식_그대로_응답한다(int httpStatus, String code, String message) throws Exception {
        mvc.perform(get("/throw/" + code))
                .andExpect(status().is(httpStatus))
                .andExpect(content().json(
                        "{\"code\":\"" + code + "\",\"message\":\"" + message + "\"}",
                        JsonCompareMode.STRICT));
    }
}
