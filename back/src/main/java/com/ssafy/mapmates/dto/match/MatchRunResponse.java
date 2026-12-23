package com.ssafy.mapmates.dto.match;

import java.util.List;
import java.util.Map;

import com.ssafy.mapmates.dto.member.MemberSummaryResponse;

/**
 * 검색·추천 결과 (E2). 점수는 0~1 이다. 후보가 없으면 results 는 빈 배열이다.
 * matchedItems 는 함께할 수 있는 일정으로, 시각은 여행지 현지 시각이다.
 * category 는 모집글 분류로, 사진이 없을 때 카드 그림을 고르는 데 쓴다.
 */
public record MatchRunResponse(int runId, String algorithmCode, int candidateCount, int eligibleCount, List<Result> results) {

    public record Result(int resultId, int rank, int postId, String title, String category, String coverImageUrl,
            MemberSummaryResponse host,
            Double scoreFinal, Double scoreAb, Double scoreBa, List<Integer> matchedPlanItemIds, long matchedMinutes,
            Long estimatedCostKrw, String hardPassText, List<Evidence> evidence, List<Item> matchedItems) {
    }

    /** direction 은 A_TO_B(내가 본 상대) 또는 B_TO_A(상대가 본 나). B_TO_A 는 값을 싣지 않는다. */
    public record Evidence(String factor, String direction, String reasonCode, Map<String, Object> safeFacts) {
    }

    public record Item(int planItemId, String placeName, String startAt, String endAt, String timeZone) {
    }
}
