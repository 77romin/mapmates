package com.ssafy.mapmates.llm;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * LLM 이 쓴 이유 설명을 검사한다 (LLM 설계 3-3). 하나라도 어기면 false 이고, 부른 쪽이 템플릿으로 바꾼다.
 * 근거에 없는 숫자·금지어·빠진 "미리 이야기할 점"처럼 사용자를 잘못 이끌 수 있는 설명을 막는 것이 목적이다.
 */
public final class ExplanationValidator {
    static final int MAX_SUMMARY = 60;
    static final int MAX_POINT = 80;
    static final int MAX_POINTS = 5;
    static final int MAX_ADJUST = 2;
    static final List<String> BANNED = List.of("안전", "보장", "확률", "성공", "믿을 수 있", "신뢰할 수 있");
    private static final Map<String, String> KIND_OF_FACT = Map.of("MATCH", "MATCH", "DIFFERENCE", "ADJUST", "UNKNOWN", "UNKNOWN");

    // "1만 5천", "8만", "5천", "80,000", "3.5" 순서로 읽는다
    private static final Pattern MAN = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*만(?:\\s*(\\d+)\\s*천)?");
    private static final Pattern CHEON = Pattern.compile("(\\d+)\\s*천");
    private static final Pattern PLAIN = Pattern.compile("\\d[\\d,]*(?:\\.\\d+)?");

    private ExplanationValidator() {
    }

    public static boolean valid(ExplainInput input, Explanation out) {
        if (out == null || out.postId() == null || out.postId() != input.postId()) return false;
        if (blank(out.summary()) || out.summary().length() > MAX_SUMMARY || !clean(out.summary(), input)) return false;
        List<Explanation.Point> points = out.points();
        if (points == null || points.isEmpty() || points.size() > MAX_POINTS) return false;

        Map<String, ExplainFact> facts = new HashMap<>();
        input.facts().forEach(f -> facts.put(f.id(), f));
        Set<String> adjustedFacts = new HashSet<>();
        int adjust = 0;
        for (Explanation.Point p : points) {
            if (p == null || blank(p.text()) || p.text().length() > MAX_POINT || !clean(p.text(), input)) return false;
            if (!KIND_OF_FACT.containsValue(p.kind())) return false;
            if (p.factIds() == null || p.factIds().isEmpty()) return false;
            for (String id : p.factIds()) {
                ExplainFact fact = facts.get(id);
                if (fact == null || !KIND_OF_FACT.get(fact.kind()).equals(p.kind())) return false;
                if ("ADJUST".equals(p.kind())) adjustedFacts.add(id);
            }
            if ("ADJUST".equals(p.kind())) adjust++;
        }
        if (adjust > MAX_ADJUST) return false;
        // 맞춰볼 점은 빠짐없이 말해야 한다. 좋은 말만 하는 설명을 막는다
        for (ExplainFact f : input.facts()) {
            if ("DIFFERENCE".equals(f.kind()) && !adjustedFacts.contains(f.id())) return false;
        }
        return true;
    }

    /** 금지어가 없고, 문장 속 숫자가 모두 입력에서 나왔는가. */
    static boolean clean(String text, ExplainInput input) {
        for (String word : BANNED) {
            if (text.contains(word)) return false;
        }
        Set<BigDecimal> allowed = allowedNumbers(input);
        for (BigDecimal n : numbers(text)) {
            if (!allowed.contains(n)) return false;
        }
        return true;
    }

    /** 문장 속 숫자. "8만" 은 80000, "1만 5천" 은 15000 으로 읽는다. */
    static List<BigDecimal> numbers(String text) {
        List<BigDecimal> out = new java.util.ArrayList<>();
        StringBuilder rest = new StringBuilder(text);
        take(MAN, rest, out, m -> {
            BigDecimal v = new BigDecimal(m.group(1)).multiply(BigDecimal.valueOf(10_000));
            if (m.group(2) != null) v = v.add(new BigDecimal(m.group(2)).multiply(BigDecimal.valueOf(1_000)));
            return v;
        });
        take(CHEON, rest, out, m -> new BigDecimal(m.group(1)).multiply(BigDecimal.valueOf(1_000)));
        take(PLAIN, rest, out, m -> new BigDecimal(m.group().replace(",", "")));
        return out;
    }

    private static void take(Pattern p, StringBuilder rest, List<BigDecimal> out, java.util.function.Function<Matcher, BigDecimal> value) {
        Matcher m = p.matcher(rest);
        StringBuilder next = new StringBuilder();
        int last = 0;
        while (m.find()) {
            out.add(norm(value.apply(m)));
            next.append(rest, last, m.start()).append(' ');
            last = m.end();
        }
        next.append(rest.substring(last));
        rest.setLength(0);
        rest.append(next);
    }

    /** 입력에 있는 숫자와, 그것을 사람이 읽는 꼴로 바꾼 값(분 → 시간). 일정 시각의 숫자도 들어간다. */
    static Set<BigDecimal> allowedNumbers(ExplainInput input) {
        Set<BigDecimal> out = new HashSet<>();
        out.add(norm(BigDecimal.valueOf(input.matchedMinutes())));
        minutesAsHours(input.matchedMinutes(), out);
        if (input.estimatedCostKrw() != null) out.add(norm(BigDecimal.valueOf(input.estimatedCostKrw())));
        out.add(norm(BigDecimal.valueOf(input.items().size())));
        for (ExplainInput.Item item : input.items()) {
            if (item.localTime() == null) continue;
            Matcher m = Pattern.compile("\\d+").matcher(item.localTime());
            while (m.find()) out.add(norm(new BigDecimal(m.group())));
        }
        for (ExplainFact f : input.facts()) {
            f.safeFacts().forEach((key, value) -> {
                if (value instanceof Number n) {
                    BigDecimal v = norm(new BigDecimal(n.toString()));
                    out.add(v);
                    out.add(norm(v.abs()));
                    if (key.endsWith("Minutes")) minutesAsHours(v.abs().longValue(), out);
                } else if (value instanceof List<?> list) {
                    out.add(norm(BigDecimal.valueOf(list.size())));
                } else if (value instanceof String s) {
                    Matcher m = Pattern.compile("\\d+").matcher(s);
                    while (m.find()) out.add(norm(new BigDecimal(m.group())));
                }
            });
        }
        return out;
    }

    private static void minutesAsHours(long minutes, Set<BigDecimal> out) {
        if (minutes % 30 == 0) out.add(norm(BigDecimal.valueOf(minutes).divide(BigDecimal.valueOf(60))));
        if (minutes >= 60) {
            out.add(norm(BigDecimal.valueOf(minutes / 60)));
            out.add(norm(BigDecimal.valueOf(minutes % 60)));
        }
    }

    private static BigDecimal norm(BigDecimal v) {
        BigDecimal s = v.stripTrailingZeros();
        return s.scale() < 0 ? s.setScale(0) : s;
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
