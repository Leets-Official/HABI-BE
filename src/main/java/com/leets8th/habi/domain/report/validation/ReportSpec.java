package com.leets8th.habi.domain.report.validation;

import static com.leets8th.habi.domain.report.validation.FieldRule.object;
import static com.leets8th.habi.domain.report.validation.FieldRule.objects;
import static com.leets8th.habi.domain.report.validation.FieldRule.text;
import static com.leets8th.habi.domain.report.validation.FieldRule.texts;

import com.leets8th.habi.domain.report.enums.ReportPlan;
import java.util.List;
import java.util.Set;

// 상품별 장 목록과 검사 기준 (노션 '유료 리포트 장별 생성표', 프롬프트 설계 09·10절)
// 글자 수는 잠정값이며 표본 검수 뒤 조정 (D-634)
// minLength: 리포트 전체의 최소 글자 수. placeholders: 본문에 쓸 수 있는 자리표시
public record ReportSpec(int minLength, Set<String> placeholders, List<ChapterSpec> chapters) {

    private static final int MANY = Integer.MAX_VALUE; // 명세에 최대 개수가 없음
    private static final FieldRule SUMMARY = texts("summary3", 3, 3);
    private static final FieldRule SCENARIO = object("scenario",
            "situation", "interpretation", "avoid", "recommend", "reason", "boundary");

    private static final ReportSpec M01 = new ReportSpec(3_500, Set.of("A", "T.1.range", "T.2.range", "T.3.range"), List.of(
            chapter(1, 220, "A.dm, A.dp, Y.2027.theme",
                    SUMMARY),
            chapter(2, 260, "Y.2027.field.*",
                    objects("fields5", 5, 5, "field", "text")
                            .firstValues("연애", "재물", "학업", "진로", "관계")),
            chapter(3, 220, "Y.2027.theme, A.tg.재성, A.tg.식상"),
            chapter(4, 220, "A.elem, Y.2027.rel",
                    texts("checks", 2, 3)),
            chapter(5, 220, "A.tg.관성, A.tg.재성, A.sal.도화, A.ctx.love"),
            chapter(6, 200, "A.tg.재성"),
            chapter(7, 220, "A.tg.인성, A.tg.식상, A.tg.관성, A.ctx.status"),
            chapter(8, 200, "A.tg.비겁, A.branchRel"),
            chapter(9, 1440, "M.*",
                    objects("months", 12, 12,
                            "month", "theme", "reading", "chance", "caution", "action")
                            .firstValues("1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12")),
            chapter(10, 300, "T.1, T.2, T.3",
                    objects("periods", 3, 3, "key", "reason").firstValues("T.1", "T.2", "T.3")),
            chapter(11, 240, "Y.2027.theme, Y.2027.field.*",
                    texts("actions", 3, 5)),
            chapter(12, 280, "Y.2027.theme, A.dm",
                    text("letter"))));

    private static final ReportSpec M02 = new ReportSpec(8_000, Set.of("A"), List.of(
            chapter(1, 400, "A.dm, A.dp, A.core.*",
                    SUMMARY),
            chapter(2, 500, "A.elem, A.yy"),
            chapter(3, 600, "A.dm, A.dp, A.stem"),
            chapter(4, 600, "A.stem, A.hidden"),
            chapter(5, 600, "A.tg.*, A.stage, A.sal.*"),
            chapter(6, 600, "A.elem, A.tg.*",
                    texts("checks", 1, MANY)),
            chapter(7, 600, "A.core.*"),
            chapter(8, 600, "A.dm, A.tg.*"),
            chapter(9, 600, "A.tg.식상, A.tg.인성, A.tg.관성, A.ctx.status"),
            chapter(10, 600, "A.tg.비겁, A.tg.재성, A.tg.관성"),
            chapter(11, 600, "A.tg.재성, A.elem"),
            chapter(12, 600, "A.tg.비겁, A.dp"),
            chapter(13, 600, "A.dp, A.tg.*, A.ctx.love"),
            chapter(14, 600, "A.elem, A.tg.*, A.mbti"),
            chapter(15, 900, "Y.2027.theme, Y.2028.theme, Y.2029.theme, Y.2030.theme, Y.2031.theme",
                    objects("years", 5, 5, "year", "theme", "prepare")
                            .firstValues("2027", "2028", "2029", "2030", "2031")),
            chapter(16, 500, "A.ctx.interest, A.core.*",
                    texts("checklist", 5, 7))));

    private static final ReportSpec M03 = new ReportSpec(8_000, Set.of("A", "B", "R.total", "R.type",
            "R.axis.spark", "R.axis.daily", "R.axis.talk", "R.axis.calm", "R.axis.repair"), List.of(
            chapter(1, 400, "R.core.*",
                    SUMMARY),
            chapter(2, 350, "R.total"),
            chapter(3, 500, "R.type"),
            fictionChapter(4, 550, "A.dm, A.dp, B.dm, B.dp"),
            chapter(5, 550, "A.tg.*, B.tg.*, A.hidden, B.hidden, R.stage"),
            chapter(6, 550, "A.dm, B.dm, A.elem, B.elem"),
            chapter(7, 600, "R.axis.spark"),
            chapter(8, 600, "R.axis.daily"),
            chapter(9, 600, "R.axis.talk"),
            chapter(10, 600, "R.axis.calm"),
            chapter(11, 600, "R.axis.repair"),
            chapter(12, 600, "R.axis.talk, R.axis.calm"),
            fictionChapter(13, 800, "R.axis.daily, R.axis.repair",
                    objects("dialogue", 6, 10, "speaker", "line")),
            chapter(14, 600, "R.axis.*, R.stage"),
            chapter(15, 650, "R.stage, R.concern"),
            chapter(16, 600, "R.core.*",
                    objects("promises", 3, 3, "title", "how"))));

    private static final ReportSpec M04 = new ReportSpec(6_000, Set.of("A", "B"), List.of(
            chapter(1, 400, "B.dm, B.dp, R.stage",
                    SUMMARY),
            chapter(2, 500, "B.dm, B.dp"),
            chapter(3, 500, "B.stem, B.hidden, B.tg.*"),
            chapter(4, 500, "B.core.*"),
            chapter(5, 500, "B.tg.*, B.dp, B.mbti"),
            chapter(6, 500, "B.core.*",
                    texts("questions", 3, 3)),
            chapter(7, 650, "R.stage, B.core.*",
                    SCENARIO),
            chapter(8, 650, "B.stem, R.stage",
                    SCENARIO),
            chapter(9, 650, "B.core.*, R.stage",
                    SCENARIO),
            chapter(10, 650, "R.stage, B.core.*",
                    SCENARIO),
            chapter(11, 650, "R.stage, B.stem",
                    SCENARIO),
            chapter(12, 650, "B.core.*, R.concern",
                    SCENARIO),
            chapter(13, 500, "B.core.*",
                    texts("avoids", 3, 4)),
            chapter(14, 500, "B.core.*, R.stage",
                    texts("actions", 1, MANY))));

    public static ReportSpec of(ReportPlan plan) {
        return switch (plan) {
            case M01 -> M01;
            case M02 -> M02;
            case M03 -> M03;
            case M04 -> M04;
        };
    }

    public ChapterSpec chapter(String chapterId) {
        return chapters.stream()
                .filter(chapter -> chapter.chapterId().equals(chapterId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("없는 장입니다: " + chapterId));
    }

    private static ChapterSpec chapter(int no, int targetLength, String evidence, FieldRule... fields) {
        return new ChapterSpec("C%02d".formatted(no), targetLength, List.of(evidence.split(", ")),
                List.of(fields), false);
    }

    // 가상 장면이 들어가 '가상'이라고 밝혀야 하는 장
    private static ChapterSpec fictionChapter(int no, int targetLength, String evidence, FieldRule... fields) {
        return new ChapterSpec("C%02d".formatted(no), targetLength, List.of(evidence.split(", ")),
                List.of(fields), true);
    }
}
