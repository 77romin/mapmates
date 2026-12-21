package com.ssafy.mapmates.matching.model;

import java.util.Set;

import com.ssafy.mapmates.dto.member.Gender;
import com.ssafy.mapmates.dto.member.Interest;

/**
 * 회원 자신에 관한 성향 (members 의 여행 성향 컬럼).
 * actualInterests 가 null 이면 입력하지 않은 것이고, 빈 집합이면 관심사가 없다고 답한 것이다.
 */
public record TravelProfile(
        int memberId,
        Integer actualPace,
        Set<Interest> actualInterests,
        Gender declaredGender,
        Integer birthYear,
        Boolean smoking) {

    public TravelProfile {
        if (actualPace != null && (actualPace < 1 || actualPace > 5)) {
            throw new IllegalArgumentException("Pace must be between 1 and 5");
        }
        actualInterests = actualInterests == null ? null : Set.copyOf(actualInterests);
    }
}
