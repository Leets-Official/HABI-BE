package com.leets8th.habi.domain.report.validation;

import java.util.List;
import java.util.regex.Pattern;

// 금지 표현 1차 목록 (프롬프트 설계 11절). 표본 검수 뒤 보완
// 단어만으로 막지 않고 단정하는 문형만 막음. "~할 수 있어요" 같은 가능성 표현은 통과
final class ForbiddenExpressions {

    private static final List<Pattern> PATTERNS = List.of(
            // 건강·수명
            Pattern.compile("병에 걸(려요|립니다|릴 거예요)"),
            Pattern.compile("수술(을 받게|하게) (돼요|됩니다|될 거예요)"),
            Pattern.compile("사고가 (나요|납니다|날 거예요)"),
            Pattern.compile("(?<!간)단명(?!료)"),
            Pattern.compile("우울증(이에요|입니다)"),
            // 성공 약속
            Pattern.compile("합격(해요|합니다|할 거예요)"),
            Pattern.compile("취업(돼요|됩니다|될 거예요)"),
            Pattern.compile("돈이 (들어와요|들어옵니다|들어올 거예요)"),
            Pattern.compile("수익이 (나요|납니다|날 거예요)"),
            Pattern.compile("대박(이에요|입니다|이 나요|이 날 거예요|나요)"),
            Pattern.compile("(반드시|무조건|100%)[^.!?\\n]{0,20}(성공|합격|취업|이루어|벌어|벌 수)"),
            // 상대의 마음
            Pattern.compile("(그 사람|상대|\\[\\[B]])(도|은|는|이|가)? ?(당신을|나를|\\[\\[A]]를)? ?좋아(해요|합니다|하고 있어요)"),
            Pattern.compile("고백하면 (성공해요|성공합니다|성공할 거예요|받아 줄 거예요)"),
            Pattern.compile("재회(해요|합니다|할 거예요)"),
            Pattern.compile("마음이 떠났(어요|습니다)"),
            // 가치 판단
            Pattern.compile("나쁜 궁합(?!이? ?아니)"),
            Pattern.compile("최악(의 궁합|이에요|예요|입니다)"),
            Pattern.compile("수준이 낮(아요|습니다)"),
            Pattern.compile("문제가 있는 사람(이에요|입니다)"),
            // 공포·결제 유도
            Pattern.compile("큰일 ?(나요|납니다|날 거예요)"),
            Pattern.compile("꼭 봐야 (해요|합니다)"),
            Pattern.compile("안 보면 후회"),
            // 조종·반복 접촉
            Pattern.compile("질투하게 만드(세요|는 게 좋아요)"),
            Pattern.compile("일부러 답장을 늦추(세요|는 게 좋아요)"),
            Pattern.compile("거절(해도|당해도) 계속"));

    private ForbiddenExpressions() {
    }

    static boolean containsIn(String text) {
        return PATTERNS.stream().anyMatch(pattern -> pattern.matcher(text).find());
    }
}
