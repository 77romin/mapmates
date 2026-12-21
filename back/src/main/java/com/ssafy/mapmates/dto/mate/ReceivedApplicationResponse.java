package com.ssafy.mapmates.dto.mate;

import java.math.BigDecimal;
import java.util.List;

import com.ssafy.mapmates.dto.member.MemberSummaryResponse;

/** 받은 요청 한 건 (D4). match 는 추천에서 온 요청일 때만 있다. */
public record ReceivedApplicationResponse(int applicationId, int postId, String postTitle, String status,
        List<Integer> planItemIds, String createdAt, MemberSummaryResponse counterpart, Match match) {

    public record Match(BigDecimal scoreFinal, int resultId) {
    }
}
