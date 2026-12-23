package com.ssafy.mapmates.dto.mate;

import java.util.List;

import com.ssafy.mapmates.dto.member.MemberSummaryResponse;

/**
 * 확정 동행 한 건 (D6). role 은 내가 모집자면 HOST, 요청자면 MATE.
 * openChatUrl 은 진행 중이거나 완료한 동행의 두 사람에게만 주고, 차단 관계면 비운다 (D27).
 * receivedReview 는 상대가 쓴 평가로, 공개된 것만 준다 (D49). reviewId 는 이 평가를 신고할 때(G1) 쓴다.
 * myReviewed 는 내가 이 동행을 평가했는지, canReview 는 지금 평가할 수 있는지다 (완료하고 7일 안, 아직 안 씀).
 */
public record CompanionResponse(int applicationId, int postId, String postTitle, String status, String role,
        MemberSummaryResponse counterpart, List<Item> items, boolean hostDone, boolean mateDone, boolean canComplete,
        String openChatUrl, boolean blocked, Review receivedReview, boolean myReviewed, boolean canReview) {

    /** 시각은 여행지 현지 시각이다. */
    public record Item(int planItemId, String placeName, String startAt, String endAt, String timeZone) {
    }

    public record Review(int reviewId, int score, String comment) {
    }
}
