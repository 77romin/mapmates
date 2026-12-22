package com.ssafy.mapmates.dto.member;

import java.util.List;

/**
 * 내 정보 (A4). 이메일은 본인 조회에서만 준다.
 * gender, birthYear 는 가입 때 받았을 수 있어 여행 성향(travelProfile)이 아직 없어도 준다.
 */
public record MeResponse(int id, String email, String nickname, String profileImageUrl, String aboutMe, String role,
        List<String> socialProviders, boolean hasPassword, TravelProfileResponse travelProfile,
        boolean needsProfile, boolean needsTravelProfile, String grade, int reviewCount, int totalMileage,
        String gender, Integer birthYear) {
}
