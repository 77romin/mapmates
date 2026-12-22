package com.ssafy.mapmates.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.ssafy.mapmates.batch.AdminBatchJob;
import com.ssafy.mapmates.batch.BatchRunner;

import lombok.RequiredArgsConstructor;

/** 완료 만료 배치 (UC13). 매시 10분에 돈다. 여러 번 돌아도 결과가 같다. */
@Component
@RequiredArgsConstructor
public class CompanionExpiryJob implements AdminBatchJob {
    private final CompanionService companionService;
    private final BatchRunner runner;

    @Override
    public String name() {
        return "companionExpiryJob";
    }

    @Override
    public String description() {
        return "일정이 끝나고 7일 안에 둘 다 완료하지 않은 동행을 미완료로 바꿔요";
    }

    @Override
    public String schedule() {
        return "매시 10분";
    }

    @Override
    public JobResult execute() {
        int expired = companionService.expireUncompleted();
        return new JobResult(expired, "동행 " + expired + "건을 NOT_COMPLETED 로 바꿨어요");
    }

    @Scheduled(cron = "0 10 * * * *")
    public void run() {
        runner.runScheduled(this);
    }
}
