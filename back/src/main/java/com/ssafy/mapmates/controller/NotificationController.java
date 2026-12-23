package com.ssafy.mapmates.controller;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.mapmates.common.LoginMember;
import com.ssafy.mapmates.common.LoginUser;
import com.ssafy.mapmates.dto.notification.NotificationResponse;
import com.ssafy.mapmates.service.NotificationService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/members/me")
@RequiredArgsConstructor
public class NotificationController {
    private final NotificationService notificationService;

    /** 종 아이콘 알림: 최근 14일, 새것부터 30개 */
    @GetMapping("/notifications")
    public Map<String, List<NotificationResponse>> notifications(@LoginMember LoginUser user) {
        return Map.of("items", notificationService.recent(user.id()));
    }
}
