package com.ssafy.mapmates.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.ssafy.mapmates.service.MatePostService.AutoCloseResult;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** 모집 자동 마감 배치 (UC19). 10분마다 돈다. 여러 번 돌아도 결과가 같다. */
@Slf4j
@Component
@RequiredArgsConstructor
public class MateAutoCloseJob {
    private final MatePostService matePostService;

    @Scheduled(cron = "0 5/10 * * * *")
    public void run() {
        AutoCloseResult r = matePostService.autoClose();
        if (r.closed() + r.ended() + r.expiredApplications() > 0) {
            log.info("모집 자동 마감: 마감 {}건, 종료 {}건, 대기 요청 만료 {}건", r.closed(), r.ended(), r.expiredApplications());
        }
    }
}
