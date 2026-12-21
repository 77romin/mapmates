package com.ssafy.mapmates.common;

import java.util.Map;

/** 서비스가 규칙 위반을 알릴 때 던지는 공통 예외. GlobalExceptionHandler 가 응답으로 바꾼다. */
public class ApiException extends RuntimeException {
    private final ErrorCode code;
    private final Map<String, Object> details;

    public ApiException(ErrorCode code) {
        this(code, code.message(), Map.of());
    }

    public ApiException(ErrorCode code, String message) {
        this(code, message, Map.of());
    }

    /** details 는 code, message 와 같은 층에 함께 내려간다 (예: WITHDRAW_BLOCKED 의 acceptedCount). */
    public ApiException(ErrorCode code, String message, Map<String, Object> details) {
        super(message);
        this.code = code;
        this.details = Map.copyOf(details);
    }

    public ErrorCode code() {
        return code;
    }

    public Map<String, Object> details() {
        return details;
    }
}
