package com.ssafy.mapmates.llm;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * 조건 뽑기(E1)에서 LLM 이 내놓는 초안 (LLM 설계 1-2). 도시 ID, 절대 시각, 확인 여부는 없다. 서버가 채운다.
 * 코드 값도 문자열로 받는다. 목록 밖 값을 받아도 읽기가 깨지지 않게 하고, 서버가 걸러 낸다.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CriteriaDraft(
        List<Place> destinations,
        List<Day> dates,
        String declaredPurpose,
        Budget budget,
        Hard hard,
        Soft soft,
        List<Source> fieldSources,
        List<String> unresolved,
        List<String> questions) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Place(String countryCode, String placeName) {
    }

    /** date 는 YYYY-MM-DD, 시각은 HH:mm. 시각이 없으면 그날 전체다. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Day(String date, String startTime, String endTime) {
    }

    /** kind: MAX(이내), MIN(이상), APPROX(정도). 범위 계산은 서버가 한다. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Budget(Long amountKrw, String kind) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Hard(Integer minSharedMinutes, List<String> allowedPartnerGenders, List<String> allowedPartnerPurposes,
            List<String> requiredPartnerInterests) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Soft(Integer preferredPace, List<String> preferredInterests, String preferredStartTime) {
    }

    /** 값이 문장의 어느 구절에서 나왔는지. 서버가 원문과 대조한다. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Source(String field, String text) {
    }
}
