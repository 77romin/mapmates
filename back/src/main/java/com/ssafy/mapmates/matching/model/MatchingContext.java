package com.ssafy.mapmates.matching.model;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.ssafy.mapmates.matching.policy.MatchingPolicy;

/** 매칭 한 번에 쓰는 요청자 정보와 공통 제약의 스냅샷. */
public record MatchingContext(
        int requesterId,
        TravelProfile requesterProfile,
        MatchingCriteria effectiveCriteria,
        Instant snapshotAt,
        Set<Integer> blockedHostIds,
        Set<Integer> activeApplicationPostIds,
        Map<Integer, List<OccupiedSchedule>> occupiedSchedulesByMember,
        Set<Integer> occupiedPlanItemIds,
        MatchingPolicy policy) {

    public MatchingContext {
        if (requesterProfile == null || effectiveCriteria == null || snapshotAt == null || policy == null) {
            throw new IllegalArgumentException("Matching context is incomplete");
        }
        blockedHostIds = blockedHostIds == null ? Set.of() : Set.copyOf(blockedHostIds);
        activeApplicationPostIds = activeApplicationPostIds == null ? Set.of() : Set.copyOf(activeApplicationPostIds);
        occupiedSchedulesByMember = occupiedSchedulesByMember == null ? Map.of() : Map.copyOf(occupiedSchedulesByMember);
        occupiedPlanItemIds = occupiedPlanItemIds == null ? Set.of() : Set.copyOf(occupiedPlanItemIds);
    }

    public List<OccupiedSchedule> occupiedOf(int memberId) {
        return occupiedSchedulesByMember.getOrDefault(memberId, List.of());
    }
}
