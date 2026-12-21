package com.ssafy.mapmates.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** 완료 만료 배치 (UC13). 매시 10분에 돈다. 여러 번 돌아도 결과가 같다. */
@Slf4j
@Component
@RequiredArgsConstructor
public class CompanionExpiryJob {
    private final CompanionService companionService;

    @Scheduled(cron = "0 10 * * * *")
    public void run() {
        int expired = companionService.expireUncompleted();
        if (expired > 0) log.info("완료 만료: {}건을 NOT_COMPLETED 로 바꿨어요", expired);
    }
}
