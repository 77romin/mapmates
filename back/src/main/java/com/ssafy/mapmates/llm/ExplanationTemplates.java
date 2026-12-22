package com.ssafy.mapmates.llm;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * LLM 없이 만드는 이유 설명 (LLM 설계 3-4). 4위 아래, LLM 실패, 검증 실패 때 쓴다.
 * 이유 코드마다 문장을 정해 두고, 모집자 쪽(B_TO_A)은 값을 쓰지 않는다.
 */
public final class ExplanationTemplates {
    private ExplanationTemplates() {
    }

    public static Explanation of(ExplainInput input) {
        List<Explanation.Point> match = new ArrayList<>();
        List<Explanation.Point> adjust = new ArrayList<>();
        List<Explanation.Point> unknown = new ArrayList<>();
        for (ExplainFact f : input.facts()) {
            String text = text(f);
            if (text == null) continue;
            Explanation.Point p = new Explanation.Point(kindOf(f), List.of(f.id()), text);
            switch (p.kind()) {
                case "MATCH" -> match.add(p);
                case "ADJUST" -> adjust.add(p);
                default -> unknown.add(p);
            }
        }
        List<Explanation.Point> points = new ArrayList<>(adjust);
        points.addAll(0, match);
        points.addAll(unknown);
        // 맞춰볼 점(최대 2개)은 빼지 않고, 넘치면 모르는 항목부터 덜어 낸다
        while (points.size() > ExplanationValidator.MAX_POINTS) points.remove(points.size() - 1);
        return new Explanation(input.postId(), null, points);
    }

    static String kindOf(ExplainFact f) {
        return switch (f.kind()) {
            case "MATCH" -> "MATCH";
            case "DIFFERENCE" -> "ADJUST";
            default -> "UNKNOWN";
        };
    }

    static String text(ExplainFact f) {
        boolean host = "B_TO_A".equals(f.direction());
        return switch (f.reasonCode()) {
            case "PACE_MATCH" -> host ? "모집자가 바라는 여행 속도와 맞아요." : "여행 속도가 비슷해요.";
            case "PACE_DIFF" -> (host ? "모집자가 바라는 여행 속도와 차이가 있어요." : "여행 속도에 차이가 있어요.") + " 쉬는 시간을 미리 정해 보세요.";
            case "PACE_UNKNOWN" -> "여행 속도는 비교하지 못했어요.";
            case "BUDGET_IN_RANGE" -> host ? "모집자가 바라는 예산 안이에요."
                    : f.safeFacts().get("estimatedCostKrw") instanceof Number n ? "예상 비용 " + won(n) + "원으로 바라는 예산 안이에요."
                    : "바라는 예산 안이에요.";
            case "BUDGET_OVER" -> host ? "모집자가 바라는 예산과 차이가 있어요. 비용을 미리 이야기해 보세요."
                    : f.safeFacts().get("overKrw") instanceof Number n ? "예상 비용이 바라는 예산보다 " + won(n) + "원 많아요. 비용을 미리 나눠 보세요."
                    : "예상 비용이 바라는 예산보다 많아요. 비용을 미리 나눠 보세요.";
            case "BUDGET_UNDER" -> host ? "모집자가 바라는 예산과 차이가 있어요. 비용을 미리 이야기해 보세요."
                    : f.safeFacts().get("underKrw") instanceof Number n ? "예상 비용이 바라는 예산보다 " + won(n) + "원 적어요. 쓰고 싶은 곳을 미리 나눠 보세요."
                    : "예상 비용이 바라는 예산보다 적어요. 쓰고 싶은 곳을 미리 나눠 보세요.";
            case "BUDGET_UNKNOWN" -> "비용 정보가 없어 예산은 비교하지 못했어요.";
            case "INTEREST_ALL", "INTEREST_SOME" -> host ? "모집자가 바라는 관심사와 맞아요." : interests(f);
            case "INTEREST_NONE" -> (host ? "모집자가 바라는 관심사와 달라요." : "겹치는 관심사가 없어요.") + " 하고 싶은 것을 미리 나눠 보세요.";
            case "INTEREST_UNKNOWN" -> "관심사는 비교하지 못했어요.";
            case "START_TIME_MATCH" -> host ? "모집자가 바라는 시작 시간과 맞아요." : "시작 시간이 잘 맞아요.";
            case "START_TIME_DIFF" -> host ? "모집자가 바라는 시작 시간과 차이가 있어요. 만날 시간을 미리 정해 보세요."
                    : f.safeFacts().get("differenceMinutes") instanceof Number n ? "시작 시간이 " + Math.abs(n.longValue()) + "분쯤 차이 나요. 만날 시간을 미리 정해 보세요."
                    : "시작 시간에 차이가 있어요. 만날 시간을 미리 정해 보세요.";
            case "START_TIME_UNKNOWN" -> "시작 시간은 비교하지 못했어요.";
            default -> null;
        };
    }

    private static String interests(ExplainFact f) {
        if (f.safeFacts().get("commonInterests") instanceof List<?> list && !list.isEmpty()) {
            return "공통 관심사: " + String.join(", ", list.stream().map(String::valueOf).toList());
        }
        return "관심사가 겹쳐요.";
    }

    private static String won(Number n) {
        return NumberFormat.getIntegerInstance(Locale.KOREA).format(n.longValue());
    }
}
