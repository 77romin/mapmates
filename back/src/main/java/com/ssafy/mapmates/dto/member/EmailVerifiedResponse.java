package com.ssafy.mapmates.dto.member;

/** 인증한 이메일로 가입할 수 있는 남은 시간 (초). */
public record EmailVerifiedResponse(boolean verified, long validForSeconds) {
}
