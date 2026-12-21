package com.ssafy.mapmates.common;

import org.springframework.http.HttpStatus;

/**
 * 에러 응답의 code 값. 이름은 도메인_이유 대문자로 짓는다. 프론트는 이 값으로 분기한다 (D29).
 * message 는 기본 문구이고, 던질 때 바꿀 수 있다.
 */
public enum ErrorCode {
    // 공통
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "요청 형식이 올바르지 않아요"),
    LOGIN_REQUIRED(HttpStatus.UNAUTHORIZED, "로그인이 필요해요"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "권한이 없어요"),
    NOT_FOUND(HttpStatus.NOT_FOUND, "찾을 수 없어요"),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 요청이에요"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했어요"),

    // 회원 · 인증
    REQUIRED_AGREEMENT_MISSING(HttpStatus.BAD_REQUEST, "필수 약관에 동의해 주세요"),
    CONFIRM_TEXT_MISMATCH(HttpStatus.BAD_REQUEST, "확인 문구가 맞지 않아요"),
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 맞지 않아요"),
    ACCOUNT_WITHDRAWN(HttpStatus.FORBIDDEN, "탈퇴한 계정이에요"),
    ACCOUNT_SUSPENDED(HttpStatus.FORBIDDEN, "정지된 계정이에요"),
    SIGNUP_INCOMPLETE(HttpStatus.FORBIDDEN, "가입을 먼저 마무리해 주세요"),
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "없거나 탈퇴한 회원이에요"),
    EMAIL_DUPLICATED(HttpStatus.CONFLICT, "이미 가입한 이메일이에요"),
    NICKNAME_DUPLICATED(HttpStatus.CONFLICT, "이미 쓰고 있는 닉네임이에요"),
    WITHDRAW_BLOCKED(HttpStatus.CONFLICT, "진행 중인 동행을 먼저 정리해 주세요"),
    SIGNUP_ALREADY_DONE(HttpStatus.CONFLICT, "이미 가입을 마무리했어요"),
    INVALID_IMAGE(HttpStatus.BAD_REQUEST, "JPG 또는 PNG 사진을 올려 주세요"),
    IMAGE_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "사진은 5MB 이하로 올려 주세요"),

    // 소셜 로그인. 브라우저를 프론트로 돌려보낼 때 code 만 붙여 준다
    OAUTH_PROVIDER_UNSUPPORTED(HttpStatus.NOT_FOUND, "지원하지 않는 로그인 방식이에요"),
    OAUTH_NOT_CONFIGURED(HttpStatus.SERVICE_UNAVAILABLE, "아직 준비되지 않은 로그인 방식이에요"),
    OAUTH_CANCELLED(HttpStatus.BAD_REQUEST, "로그인을 취소했어요"),
    OAUTH_STATE_INVALID(HttpStatus.BAD_REQUEST, "로그인 요청이 만료됐어요. 다시 시도해 주세요"),
    OAUTH_FAILED(HttpStatus.BAD_GATEWAY, "로그인하지 못했어요. 잠시 뒤 다시 시도해 주세요"),

    // 동행 요청 · 진행
    APPLICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 요청이에요"),
    BLOCKED_RELATION(HttpStatus.FORBIDDEN, "함께할 수 없는 상대예요"),
    POST_CLOSED(HttpStatus.CONFLICT, "마감된 모집글이에요"),
    APPLICATION_NOT_PENDING(HttpStatus.CONFLICT, "이미 처리했거나 취소된 요청이에요"),
    COUNTERPART_INACTIVE(HttpStatus.CONFLICT, "탈퇴했거나 정지된 회원의 요청이에요"),
    HARD_CONDITION_MISMATCH(HttpStatus.CONFLICT, "모집글의 필수 조건과 맞지 않아요"),
    SCHEDULE_CONFLICT(HttpStatus.CONFLICT, "이미 확정된 다른 동행과 시간이 겹쳐요"),
    SLOT_FULL(HttpStatus.CONFLICT, "이미 동행이 정해진 일정이 있어요"),
    COMPANION_NOT_ACCEPTED(HttpStatus.CONFLICT, "진행 중인 동행이 아니에요"),
    SCHEDULE_NOT_ENDED(HttpStatus.CONFLICT, "일정이 끝난 뒤에 완료할 수 있어요"),
    COMPLETE_ALREADY_PRESSED(HttpStatus.CONFLICT, "이미 완료를 눌렀어요"),

    // 사용자 보호
    REPORT_SELF(HttpStatus.BAD_REQUEST, "자기 자신은 신고할 수 없어요"),
    REPORT_TARGET_NOT_FOUND(HttpStatus.NOT_FOUND, "신고할 대상을 찾을 수 없어요"),
    REPORT_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 신고예요"),
    BLOCK_SELF(HttpStatus.BAD_REQUEST, "자기 자신은 차단할 수 없어요"),
    ALREADY_BLOCKED(HttpStatus.CONFLICT, "이미 차단한 회원이에요"),

    // 평가·마일리지·계정 관리 (F, H6~H10)
    REVIEW_NOT_ALLOWED(HttpStatus.CONFLICT, "완료한 동행만 평가할 수 있어요"),
    REVIEW_PERIOD_OVER(HttpStatus.CONFLICT, "평가할 수 있는 기간이 지났어요"),
    REVIEW_ALREADY_WRITTEN(HttpStatus.CONFLICT, "이미 평가했어요"),
    REVIEW_NOT_FOUND(HttpStatus.NOT_FOUND, "평가를 찾을 수 없어요"),
    MILEAGE_INSUFFICIENT(HttpStatus.CONFLICT, "가진 마일리지보다 많이 뺄 수 없어요"),
    MEMBER_STATUS_UNCHANGEABLE(HttpStatus.CONFLICT, "상태를 바꿀 수 없는 계정이에요"),

    // AI 매칭
    MATCH_CRITERIA_UNCONFIRMED(HttpStatus.BAD_REQUEST, "검색 조건을 먼저 확인해 주세요"),
    MATCH_RUN_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 검색이에요"),
    TRAVEL_PROFILE_REQUIRED(HttpStatus.CONFLICT, "나의 여행 성향을 먼저 알려 주세요");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus status() {
        return status;
    }

    public String message() {
        return message;
    }
}
