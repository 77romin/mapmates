package com.ssafy.mapmates.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** 대기 요청 만료 배치 (D30, UC07). 10분마다 돈다. 여러 번 돌아도 결과가 같다. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ApplicationExpiryJob {
    private final MateApplicationService applicationService;

    @Scheduled(cron = "0 */10 * * * *", zone = "Asia/Seoul")
    public void run() {
        int expired = applicationService.expireStartedPending();
        if (expired > 0) log.info("대기 요청 만료: {}건을 EXPIRED 로 바꿨어요", expired);
    }
}
