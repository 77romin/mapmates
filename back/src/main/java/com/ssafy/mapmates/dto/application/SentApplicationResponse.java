package com.ssafy.mapmates.dto.application;

import java.math.BigDecimal;
import java.util.List;

import com.ssafy.mapmates.dto.member.MemberSummaryResponse;

/**
 * 보낸 요청 한 건 (D2). counterpart 는 모집자다. createdAt 은 UTC(Z)다.
 * match 는 추천에서 보낸 요청일 때만 있다.
 */
public record SentApplicationResponse(int applicationId, int postId, String postTitle, String status,
        List<Integer> planItemIds, String createdAt, MemberSummaryResponse counterpart, Match match) {

    public record Match(BigDecimal scoreFinal, int resultId) {
    }
}
