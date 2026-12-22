package com.ssafy.mapmates.dto.comment;

import java.time.LocalDateTime;

import lombok.Data;

/** mate_post_comments 한 줄과 작성자 정보. 내부용. */
@Data
public class CommentRow {
    private int id;
    private int postId;
    private int memberId;
    private Integer parentId;
    private String content;
    private LocalDateTime createdAtUtc;
    private LocalDateTime deletedAtUtc;

    // 조회 전용
    private String nickname;
    private String profileImageKey;
    private String grade;
    private String accountStatus;

    public boolean isDeleted() {
        return deletedAtUtc != null;
    }
}
