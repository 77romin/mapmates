package com.ssafy.mapmates.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.ssafy.mapmates.batch.AdminBatchJob;
import com.ssafy.mapmates.batch.BatchRunner;

import lombok.RequiredArgsConstructor;

/** 대기 요청 만료 배치 (D30, UC07). 10분마다 돈다. 여러 번 돌아도 결과가 같다. */
@Component
@RequiredArgsConstructor
public class ApplicationExpiryJob implements AdminBatchJob {
    private final MateApplicationService applicationService;
    private final BatchRunner runner;

    @Override
    public String name() {
        return "applicationExpiryJob";
    }

    @Override
    public String description() {
        return "고른 일정이 시작된 대기 요청을 만료해요";
    }

    @Override
    public String schedule() {
        return "10분마다";
    }

    @Override
    public JobResult execute() {
        int expired = applicationService.expireStartedPending();
        return new JobResult(expired, "대기 요청 " + expired + "건을 만료했어요");
    }

    @Scheduled(cron = "0 */10 * * * *", zone = "Asia/Seoul")
    public void run() {
        runner.runScheduled(this);
    }
}
