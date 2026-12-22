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
    PASSWORD_MISMATCH(HttpStatus.BAD_REQUEST, "지금 비밀번호가 맞지 않아요"),
    RESET_TOKEN_INVALID(HttpStatus.BAD_REQUEST, "링크가 만료됐거나 이미 썼어요. 비밀번호 찾기를 다시 해 주세요"),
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

    // 이메일 인증
    EMAIL_NOT_VERIFIED(HttpStatus.FORBIDDEN, "이메일 인증을 먼저 해 주세요"),
    EMAIL_CODE_MISMATCH(HttpStatus.BAD_REQUEST, "인증번호가 맞지 않아요"),
    EMAIL_CODE_EXPIRED(HttpStatus.BAD_REQUEST, "인증번호가 만료됐어요. 다시 받아 주세요"),
    EMAIL_CODE_LOCKED(HttpStatus.TOO_MANY_REQUESTS, "여러 번 틀렸어요. 인증번호를 다시 받아 주세요"),
    EMAIL_SEND_TOO_OFTEN(HttpStatus.TOO_MANY_REQUESTS, "잠시 뒤에 다시 보낼 수 있어요"),
    EMAIL_SEND_FAILED(HttpStatus.BAD_GATEWAY, "메일을 보내지 못했어요. 주소를 확인하고 다시 시도해 주세요"),

    // 소셜 로그인. 브라우저를 프론트로 돌려보낼 때 code 만 붙여 준다
    OAUTH_PROVIDER_UNSUPPORTED(HttpStatus.NOT_FOUND, "지원하지 않는 로그인 방식이에요"),
    OAUTH_NOT_CONFIGURED(HttpStatus.SERVICE_UNAVAILABLE, "아직 준비되지 않은 로그인 방식이에요"),
    OAUTH_CANCELLED(HttpStatus.BAD_REQUEST, "로그인을 취소했어요"),
    OAUTH_STATE_INVALID(HttpStatus.BAD_REQUEST, "로그인 요청이 만료됐어요. 다시 시도해 주세요"),
    OAUTH_FAILED(HttpStatus.BAD_GATEWAY, "로그인하지 못했어요. 잠시 뒤 다시 시도해 주세요"),

    // 관리자 배치
    BATCH_JOB_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 배치예요"),
    BATCH_ALREADY_RUNNING(HttpStatus.CONFLICT, "이 배치가 지금 돌고 있어요. 끝난 뒤 다시 눌러 주세요"),

    // 여행 일정
    PLAN_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 일정이에요"),
    PLAN_REGION_INVALID(HttpStatus.BAD_REQUEST, "여행지는 해외 도시나 국내 지역 하나만 골라 주세요"),
    PLAN_PERIOD_INVALID(HttpStatus.BAD_REQUEST, "여행 종료일은 시작일과 같거나 뒤여야 해요"),
    PLACE_NOT_FOUND(HttpStatus.BAD_REQUEST, "없는 장소나 도시가 들어 있어요"),
    PLAN_PLACE_REGION_MISMATCH(HttpStatus.BAD_REQUEST, "여행지와 다른 나라의 장소가 들어 있어요"),
    PLAN_ITEM_TIME_INVALID(HttpStatus.BAD_REQUEST, "방문 종료 시각은 시작 시각보다 뒤여야 해요"),
    PLAN_ITEM_OUT_OF_PERIOD(HttpStatus.BAD_REQUEST, "방문 시각은 여행 기간 안이어야 해요"),
    PLAN_ITEM_TIME_OVERLAP(HttpStatus.BAD_REQUEST, "방문 시간이 겹치는 일정이 있어요"),
    PLAN_ITEM_NOT_FOUND(HttpStatus.BAD_REQUEST, "이 일정에 없는 항목이에요"),
    PLAN_VERSION_CONFLICT(HttpStatus.CONFLICT, "다른 곳에서 먼저 고쳤어요. 새로고침한 뒤 다시 고쳐 주세요"),
    PLAN_ITEM_LOCKED(HttpStatus.CONFLICT, "동행 요청에 들어간 일정은 메모 말고는 바꾸거나 뺄 수 없어요"),
    PLAN_ITEM_REFERENCED(HttpStatus.CONFLICT, "동행 요청 기록이 있는 일정은 뺄 수 없어요"),
    PLAN_POST_FIXED(HttpStatus.CONFLICT, "모집글이 있는 일정은 여행지와 통화를 바꿀 수 없어요"),
    PLAN_HAS_POST(HttpStatus.CONFLICT, "모집글이 있는 일정은 지울 수 없어요. 모집글을 먼저 지워 주세요"),

    // 동행 모집글
    POST_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 모집글이에요"),
    POST_ITEM_INVALID(HttpStatus.BAD_REQUEST, "함께할 일정은 모집글에 보여 줄 일정 안에서 골라 주세요"),
    POST_ITEM_PAST(HttpStatus.BAD_REQUEST, "이미 시작한 일정은 모집글에 올릴 수 없어요"),
    POST_DEADLINE_INVALID(HttpStatus.BAD_REQUEST, "모집 마감은 지금보다 뒤여야 해요"),
    POST_ALREADY_EXISTS(HttpStatus.CONFLICT, "이 일정에는 이미 모집글이 있어요"),
    POST_ITEM_IN_USE(HttpStatus.CONFLICT, "동행 요청에 들어간 일정은 모집글에서 뺄 수 없어요"),
    POST_HAS_APPLICATIONS(HttpStatus.CONFLICT, "동행 요청을 받은 모집글은 지울 수 없어요. 모집 종료를 써 주세요"),
    POST_HAS_REPORTED_COMMENTS(HttpStatus.CONFLICT, "신고된 댓글이 있는 글은 지울 수 없어요. 모집 종료를 써 주세요"),

    // 모집글 댓글
    COMMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 댓글이에요"),
    REPLY_DEPTH_EXCEEDED(HttpStatus.BAD_REQUEST, "답글에는 답글을 달 수 없어요"),
    COMMENT_DELETED(HttpStatus.CONFLICT, "삭제된 댓글에는 답글을 달 수 없어요"),

    // 동행 요청 · 진행
    APPLICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 요청이에요"),
    APPLICATION_DUPLICATED(HttpStatus.CONFLICT, "이 모집글에 이미 보낸 요청이 있어요"),
    BLOCKED_RELATION(HttpStatus.FORBIDDEN, "함께할 수 없는 상대예요"),
    POST_CLOSED(HttpStatus.CONFLICT, "마감된 모집글이에요"),
    APPLICATION_NOT_PENDING(HttpStatus.CONFLICT, "이미 처리했거나 취소된 요청이에요"),
    COUNTERPART_INACTIVE(HttpStatus.CONFLICT, "탈퇴했거나 정지된 회원의 요청이에요"),
    HARD_CONDITION_MISMATCH(HttpStatus.CONFLICT, "모집글의 필수 조건과 맞지 않아요"),
    SCHEDULE_CONFLICT(HttpStatus.CONFLICT, "이미 확정된 다른 동행과 시간이 겹쳐요"),
    SLOT_FULL(HttpStatus.CONFLICT, "이미 동행이 정해진 일정이 있어요"),
    PLAN_ITEM_STARTED(HttpStatus.CONFLICT, "이미 시작한 일정이 있어 수락할 수 없어요"),
    COMPANION_NOT_ACCEPTED(HttpStatus.CONFLICT, "진행 중인 동행이 아니에요"),
    SCHEDULE_NOT_ENDED(HttpStatus.CONFLICT, "일정이 끝난 뒤에 완료할 수 있어요"),
    COMPLETE_ALREADY_PRESSED(HttpStatus.CONFLICT, "이미 완료를 눌렀어요"),

    // 사용자 보호
    REPORT_SELF(HttpStatus.BAD_REQUEST, "자기 자신은 신고할 수 없어요"),
    REPORT_DUPLICATED(HttpStatus.CONFLICT, "이미 신고했어요. 처리 결과를 기다려 주세요"),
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
    LLM_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "말로 찾기를 지금 못 써요. 조건을 직접 골라 주세요"),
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
