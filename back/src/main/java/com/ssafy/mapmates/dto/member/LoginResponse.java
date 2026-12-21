package com.ssafy.mapmates.dto.member;

public record LoginResponse(String token, MemberSummary member, boolean needsProfile, boolean needsTravelProfile) {

    public record MemberSummary(int id, String nickname, String profileImageUrl, String role) {
    }

    @Override
    public String toString() {
        return "LoginResponse[member=" + member + "]";
    }
}
