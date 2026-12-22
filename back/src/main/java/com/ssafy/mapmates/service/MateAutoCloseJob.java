package com.ssafy.mapmates.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.ssafy.mapmates.batch.AdminBatchJob;
import com.ssafy.mapmates.batch.BatchRunner;
import com.ssafy.mapmates.service.MatePostService.AutoCloseResult;

import lombok.RequiredArgsConstructor;

/** 모집 자동 마감 배치 (UC19). 10분마다 돈다. 여러 번 돌아도 결과가 같다. */
@Component
@RequiredArgsConstructor
public class MateAutoCloseJob implements AdminBatchJob {
    private final MatePostService matePostService;
    private final BatchRunner runner;

    @Override
    public String name() {
        return "mateAutoCloseJob";
    }

    @Override
    public String description() {
        return "마감이 지난 모집글을 닫고, 일정이 끝난 모집글을 종료해요";
    }

    @Override
    public String schedule() {
        return "10분마다 (5분, 15분, …)";
    }

    @Override
    public JobResult execute() {
        AutoCloseResult r = matePostService.autoClose();
        return new JobResult(r.closed() + r.ended() + r.expiredApplications(),
                "마감 %d건, 종료 %d건, 대기 요청 만료 %d건".formatted(r.closed(), r.ended(), r.expiredApplications()));
    }

    @Scheduled(cron = "0 5/10 * * * *")
    public void run() {
        runner.runScheduled(this);
    }
}
