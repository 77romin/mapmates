package com.ssafy.mapmates.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.mapmates.dao.NotificationDao;
import com.ssafy.mapmates.dto.notification.NotificationResponse;
import com.ssafy.mapmates.dto.notification.NotificationRow;

import lombok.RequiredArgsConstructor;

/** 종 아이콘 알림. 저장하지 않고 최근 댓글·동행 요청에서 모아 준다. */
@Service
@RequiredArgsConstructor
public class NotificationService {
    static final int DAYS = 14;
    static final int SIZE = 30;

    private final NotificationDao notificationDao;

    @Transactional(readOnly = true)
    public List<NotificationResponse> recent(int memberId) {
        return notificationDao.findRecent(memberId, DAYS, SIZE).stream().map(NotificationService::toResponse).toList();
    }

    private static NotificationResponse toResponse(NotificationRow row) {
        String group = row.getType().equals("COMMENT") || row.getType().equals("REPLY") ? "c" : "a";
        // 수락·거절은 같은 요청의 대기 알림과 다른 알림이라 종류까지 붙인다
        String id = group + row.getSourceId() + (group.equals("a") ? "-" + row.getType() : "");
        String nickname = row.getActorNickname() == null ? "탈퇴한 회원" : row.getActorNickname();
        return new NotificationResponse(id, row.getType(), row.getPostId(), row.getPostTitle(), nickname,
                row.getPreview(), PlanService.utcText(row.getCreatedAtUtc()));
    }
}
