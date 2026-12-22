package com.ssafy.mapmates.dto.member;

/** 인증번호가 유효한 시간과 다시 보낼 수 있을 때까지의 시간 (초). */
public record EmailCodeSentResponse(long expiresInSeconds, long resendAfterSeconds) {
}
