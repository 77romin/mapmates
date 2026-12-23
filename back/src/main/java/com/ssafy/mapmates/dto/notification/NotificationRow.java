package com.ssafy.mapmates.dto.notification;

import java.time.LocalDateTime;

import lombok.Data;

/** 알림 한 줄. 내부용. sourceId 는 댓글 id 또는 동행 요청 id 다. */
@Data
public class NotificationRow {
    private String type;
    private int sourceId;
    private int postId;
    private String postTitle;
    private String actorNickname;
    private String preview;
    private LocalDateTime createdAtUtc;
}
