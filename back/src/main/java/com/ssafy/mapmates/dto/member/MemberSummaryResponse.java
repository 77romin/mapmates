package com.ssafy.mapmates.dto.member;

/**
 * 다른 회원을 보여 줄 때 쓰는 요약 (작성자·상대 표시 공통 규칙).
 * 탈퇴한 회원은 memberId 와 사진이 null, nickname 이 "탈퇴한 회원", withdrawn 이 true 다 (D33).
 */
public record MemberSummaryResponse(Integer memberId, String nickname, String profileImageUrl, String grade, boolean withdrawn) {
    public static final String WITHDRAWN_NICKNAME = "탈퇴한 회원";

    public static MemberSummaryResponse withdrawnMember() {
        return new MemberSummaryResponse(null, WITHDRAWN_NICKNAME, null, null, true);
    }
}
