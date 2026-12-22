package com.ssafy.mapmates.dto.member;

/** 내가 차단한 회원 (G4). memberId 는 차단을 풀 때 쓴다. blockedAt 은 한국 시각이다. */
public record BlockedMemberResponse(int memberId, String nickname, String profileImageUrl, boolean withdrawn, String blockedAt) {
}
