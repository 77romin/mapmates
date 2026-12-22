package com.ssafy.mapmates.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** 평가 공개 배치 (UC20). 매시 20분에 돈다. 여러 번 돌아도 결과가 같다. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReviewPublishJob {
    private final ReviewService reviewService;

    @Scheduled(cron = "0 20 * * * *")
    public void run() {
        int published = reviewService.publishDue();
        if (published > 0) log.info("평가 공개: {}건을 공개하고 평점·등급을 갱신했어요", published);
    }
}
