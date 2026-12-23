package com.ssafy.mapmates.dto.notification;

/**
 * 종 아이콘에 보여 줄 알림 한 줄. 알림 테이블 없이 댓글·동행 요청에서 바로 모은다.
 * type: COMMENT(내 글의 댓글) / REPLY(내 댓글의 답글) / REQUEST(받은 동행 요청) / ACCEPTED·REJECTED(보낸 요청의 결과).
 * id 는 화면이 같은 알림을 가려낼 때 쓴다. createdAt 은 UTC(Z)다. 읽음은 화면(브라우저)이 기억한다.
 */
public record NotificationResponse(String id, String type, int postId, String postTitle, String actorNickname,
        String preview, String createdAt) {
}
