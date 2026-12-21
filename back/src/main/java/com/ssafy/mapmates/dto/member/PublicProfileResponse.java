package com.ssafy.mapmates.dto.member;

import java.math.BigDecimal;
import java.util.List;

/** 여행자 공개 프로필 (A8). 이메일·성별·나이는 싣지 않는다. */
public record PublicProfileResponse(int memberId, String nickname, String profileImageUrl, String aboutMe,
        Integer pace, List<String> interests, Boolean smoking, String grade, int reviewCount,
        BigDecimal adjustedScore, int completedCount) {
}
