package com.ssafy.mapmates.dto.mate;

import java.math.BigDecimal;
import java.util.List;

import com.ssafy.mapmates.dto.member.MemberSummaryResponse;

/**
 * 받은 요청 한 건 (D4). match 는 추천에서 온 요청일 때만 있다.
 * message 는 요청자가 남긴 말(없으면 null), items 는 요청자가 고른 일정이다. 모집자가 수락할지 정할 때 본다.
 */
public record ReceivedApplicationResponse(int applicationId, int postId, String postTitle, String status,
        List<Integer> planItemIds, List<CompanionResponse.Item> items, String message, String createdAt,
        MemberSummaryResponse counterpart, Match match) {

    public record Match(BigDecimal scoreFinal, int resultId) {
    }
}
