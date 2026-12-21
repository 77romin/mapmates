package com.ssafy.mapmates.dto.post;

import java.math.BigDecimal;
import java.util.List;

import com.ssafy.mapmates.dto.member.MemberSummaryResponse;

/**
 * 모집글 목록의 카드 한 장 (C1). 홈(S00), 모집 목록(S01), 지도(S19)가 같이 쓴다.
 * dates 는 공개 일정의 현지 날짜, deadlineAt 은 UTC(Z)다. 매칭 점수는 주지 않는다 (D44).
 */
public record MatePostCardResponse(
        int postId,
        String title,
        String status,
        String cityName,
        List<String> dates,
        String purpose,
        String category,
        Integer estimatedCostKrw,
        int publicItemCount,
        int openItemCount,
        boolean partialAvailable,
        String deadlineAt,
        boolean closingSoon,
        int commentCount,
        String coverImageUrl,
        BigDecimal lat,
        BigDecimal lng,
        MemberSummaryResponse host) {
}
