package com.ssafy.mapmates.llm;

import java.util.Map;

/** 이유 설명에 쓰는 한국어 이름. 코드(PHOTOGRAPHY)를 문장에 그대로 쓰지 않게 한다. */
public final class ExplainLabels {
    public static final Map<String, String> INTERESTS = Map.of("PHOTOGRAPHY", "사진 촬영", "FOOD", "맛집 탐방", "NATURE", "자연",
            "CULTURE", "문화·역사", "SHOPPING", "쇼핑", "ACTIVITY", "액티비티", "CAFE", "카페", "NIGHTLIFE", "밤 문화",
            "RELAXATION", "휴식");

    private ExplainLabels() {
    }

    public static String interest(Object code) {
        String s = String.valueOf(code);
        return INTERESTS.getOrDefault(s, s);
    }
}
