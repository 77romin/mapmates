package com.ssafy.mapmates.dto.mate;

/** mate_applications.status. ACCEPTED 인 요청이 확정 동행이다 (D23). */
public enum ApplicationStatus {
    PENDING, ACCEPTED, REJECTED, CANCELED, EXPIRED, COMPLETED, NOT_COMPLETED;

    /** 쿼리 값을 읽는다. 모르는 값이면 null. */
    public static ApplicationStatus parse(String value) {
        for (ApplicationStatus status : values()) {
            if (status.name().equals(value)) return status;
        }
        return null;
    }
}
