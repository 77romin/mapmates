package com.ssafy.mapmates.batch;

/**
 * 관리자 배치 화면(S24)에 나오는 배치. 정해진 시각에는 @Scheduled 가, 관리자가 누르면 H5 가 BatchRunner 로 돌린다.
 * execute 는 여러 번 돌아도 결과가 같아야 한다 (조건부 UPDATE).
 */
public interface AdminBatchJob {
    /** 화면과 API 경로에 쓰는 이름. 예: mateAutoCloseJob */
    String name();

    /** 하는 일 한 줄 */
    String description();

    /** 도는 시각을 사람이 읽는 말로. 예: 10분마다 */
    String schedule();

    JobResult execute();

    /** processed 는 바꾼 줄 수, summary 는 이력에 남길 한 줄이다. */
    record JobResult(int processed, String summary) {
    }
}
