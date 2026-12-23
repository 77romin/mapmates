package com.ssafy.mapmates.dto.post;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.ssafy.mapmates.dto.member.MemberSummaryResponse;

/**
 * 모집글 상세 (C2). S04 상세와 S21 팝업이 같이 쓴다.
 * 공개 일정만 준다. isOpen 이 false 면 보이기만 하고 고를 수 없다 (D45).
 * hostView 는 작성자 본인에게만 주는 수정용 값이다. 다른 사람에게는 null 이다.
 */
public record MatePostDetailResponse(
        int postId,
        String title,
        String status,
        String content,
        String category,
        String purpose,
        String cityName,
        String timeZone,
        String coverImageUrl,
        String deadlineAt,
        int capacity,
        int commentCount,
        boolean mine,
        MemberSummaryResponse host,
        List<RouteItem> route,
        MyApplication myApplication,
        HostView hostView) {

    /** 공개 일정 하나. startAt, endAt 은 여행지 현지 시각이다. */
    public record RouteItem(int planItemId, int dayNo, int seq, String name, String imageUrl, BigDecimal lat,
            BigDecimal lng, LocalDateTime startAt, LocalDateTime endAt, int cost, boolean costKnown, boolean isOpen, int maxMates, int mateCount) {
    }

    /** 로그인한 회원이 이 모집글에 보낸 가장 최근 요청. 없으면 null. */
    public record MyApplication(int applicationId, String status, List<Integer> planItemIds) {
    }

    /** 작성자만 보는 값. 수정 화면(C4)을 채운다. */
    public record HostView(int planId, String preferredGender, Integer maxBudgetKrw, String softPreferences,
            String openChatUrl, LocalDateTime deadlineAtLocal) {
    }
}
