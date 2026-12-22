package com.ssafy.mapmates.llm;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** 이유 설명 검사 (LLM 설계 3-3). */
class ExplanationValidatorTest {
    static final ExplainInput INPUT = new ExplainInput(101, "교토 산책 동행",
            List.of(new ExplainInput.Item("니시키 시장", "12-28 11:00-12:30"), new ExplainInput.Item("기온 거리", "12-28 13:00-15:00")),
            210, 80000L,
            List.of(new ExplainFact("F1", "BUDGET", "A_TO_B", "BUDGET_IN_RANGE", "MATCH", Map.of("estimatedCostKrw", 80000)),
                    new ExplainFact("F2", "PACE", "B_TO_A", "PACE_DIFF", "DIFFERENCE", Map.of()),
                    new ExplainFact("F3", "START_TIME", "A_TO_B", "START_TIME_UNKNOWN", "UNKNOWN", Map.of("missingSide", "MINE"))));

    static Explanation.Point p(String kind, String fact, String text) {
        return new Explanation.Point(kind, List.of(fact), text);
    }

    static Explanation good(String budgetText) {
        return new Explanation(101, "니시키 시장 점심과 기온 산책을 함께할 수 있어요.", List.of(p("MATCH", "F1", budgetText),
                p("ADJUST", "F2", "모집자가 바라는 여행 속도와 차이가 있어요. 쉬는 시간을 정해 보세요."),
                p("UNKNOWN", "F3", "시작 시간은 비교하지 못했어요.")));
    }

    @Test
    void 입력에_있는_숫자는_여러_꼴로_써도_통과한다() {
        assertThat(ExplanationValidator.valid(INPUT, good("예상 비용이 8만 원으로 바라는 예산 안이에요."))).isTrue();
        assertThat(ExplanationValidator.valid(INPUT, good("예상 비용 80,000원으로 예산 안이에요."))).isTrue();
        assertThat(ExplanationValidator.valid(INPUT, good("3.5시간 함께하고 비용은 예산 안이에요."))).isTrue();
        assertThat(ExplanationValidator.valid(INPUT, good("11시에 만나 예산 안에서 다녀요."))).isTrue();
    }

    @Test
    void 입력에_없는_숫자와_금지어는_막는다() {
        assertThat(ExplanationValidator.valid(INPUT, good("예상 비용이 9만 원으로 예산 안이에요."))).isFalse();
        assertThat(ExplanationValidator.valid(INPUT, good("1만 5천 원만 더 쓰면 돼요."))).isFalse();
        assertThat(ExplanationValidator.valid(INPUT, good("예산 안이라 안전한 동행이에요."))).isFalse();
    }

    @Test
    void 맞춰볼_점을_빼거나_근거와_종류가_다르면_막는다() {
        Explanation noAdjust = new Explanation(101, "함께할 수 있어요.", List.of(p("MATCH", "F1", "예산 안이에요.")));
        Explanation wrongKind = new Explanation(101, "함께할 수 있어요.", List.of(p("MATCH", "F1", "예산 안이에요."),
                p("MATCH", "F2", "속도가 맞아요.")));
        Explanation unknownFact = new Explanation(101, "함께할 수 있어요.", List.of(p("ADJUST", "F2", "속도가 달라요."),
                p("MATCH", "F9", "관심사가 맞아요.")));
        Explanation otherPost = new Explanation(102, "함께할 수 있어요.", good("예산 안이에요.").points());

        assertThat(ExplanationValidator.valid(INPUT, noAdjust)).isFalse();
        assertThat(ExplanationValidator.valid(INPUT, wrongKind)).isFalse();
        assertThat(ExplanationValidator.valid(INPUT, unknownFact)).isFalse();
        assertThat(ExplanationValidator.valid(INPUT, otherPost)).isFalse();
    }

    @Test
    void 길이와_개수를_넘으면_막는다() {
        Explanation longSummary = new Explanation(101, "가".repeat(61), good("예산 안이에요.").points());
        assertThat(ExplanationValidator.valid(INPUT, longSummary)).isFalse();
        assertThat(ExplanationValidator.valid(INPUT, good("가".repeat(81)))).isFalse();
    }

    @Test
    void 템플릿은_맞는_점_맞춰볼_점_모르는_점_순서다() {
        Explanation t = ExplanationTemplates.of(INPUT);
        assertThat(t.summary()).isNull();
        assertThat(t.points()).extracting(Explanation.Point::kind).containsExactly("MATCH", "ADJUST", "UNKNOWN");
        assertThat(t.points().get(0).text()).isEqualTo("예상 비용 80,000원으로 바라는 예산 안이에요.");
    }
}
