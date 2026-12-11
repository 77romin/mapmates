package com.ssafy.mapmates.batch;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/**
 * 배치 실행 시각. 시각은 application.properties 의 cron 으로 바꾼다.
 * mapmates.batch.schedule-enabled=false 이면 자동 실행을 끈다. (수동 실행은 그대로 된다)
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "mapmates.batch.schedule-enabled", havingValue = "true", matchIfMissing = true)
public class BatchScheduler {
    private final BatchRunner batchRunner;

    @Scheduled(cron = "${mapmates.batch.news.cron}", zone = "Asia/Seoul")
    public void news() {
        batchRunner.run(NewsCollectJobConfig.JOB_NAME, BatchRunner.TRIGGER_SCHEDULE);
    }

    @Scheduled(cron = "${mapmates.batch.enrich.cron}", zone = "Asia/Seoul")
    public void enrich() {
        batchRunner.run(AttractionEnrichJobConfig.JOB_NAME, BatchRunner.TRIGGER_SCHEDULE);
    }

    @Scheduled(cron = "${mapmates.batch.overseas.cron}", zone = "Asia/Seoul")
    public void overseasImport() {
        batchRunner.run(OverseasImportJobConfig.JOB_NAME, BatchRunner.TRIGGER_SCHEDULE);
    }

    @Scheduled(cron = "${mapmates.batch.mate-close.cron}", zone = "Asia/Seoul")
    public void mateClose() {
        batchRunner.run(MateAutoCloseJobConfig.JOB_NAME, BatchRunner.TRIGGER_SCHEDULE);
    }
}
