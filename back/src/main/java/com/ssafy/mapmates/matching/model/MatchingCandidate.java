package com.ssafy.mapmates.matching.model;

import java.time.Instant;
import java.util.List;

/** 후보 모집글 하나와 계산에 필요한 모집자 정보. */
public record MatchingCandidate(
        int postId,
        int planId,
        int hostMemberId,
        String postTitle,
        String postStatus,
        boolean hostActive,
        Instant deadline,
        Purpose purpose,
        TravelProfile hostProfile,
        HardConstraints postHardConstraints,
        SoftPreferences postSoftPreferences,
        List<RecruitableItem> recruitableItems) {

    public MatchingCandidate {
        postHardConstraints = postHardConstraints == null ? HardConstraints.NONE : postHardConstraints;
        postSoftPreferences = postSoftPreferences == null ? SoftPreferences.NONE : postSoftPreferences;
        recruitableItems = recruitableItems == null ? List.of() : List.copyOf(recruitableItems);
    }
}
