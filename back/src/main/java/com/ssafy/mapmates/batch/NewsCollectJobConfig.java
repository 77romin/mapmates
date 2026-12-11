package com.ssafy.mapmates.batch;

import java.util.List;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

import com.ssafy.mapmates.dao.NewsDao;
import com.ssafy.mapmates.service.NewsService;

import lombok.extern.slf4j.Slf4j;

/**
 * 여행 뉴스 수집 배치.
 * 1) collectStep: 설정한 키워드마다 뉴스 RSS 를 받아 저장한다. (사용자가 화면을 열 때 기다리지 않도록 미리 채운다)
 * 2) cleanupStep: 보관 기간이 지난 뉴스를 지운다.
 */
@Configuration
@Slf4j
public class NewsCollectJobConfig {
    public static final String JOB_NAME = "newsCollectJob";

    @Bean
    public Job newsCollectJob(JobRepository jobRepository, Step newsCollectStep, Step newsCleanupStep) {
        return new JobBuilder(JOB_NAME, jobRepository).start(newsCollectStep).next(newsCleanupStep).build();
    }

    @Bean
    public Step newsCollectStep(JobRepository jobRepository, PlatformTransactionManager tx, NewsService newsService,
            @Value("${mapmates.batch.news.keywords}") List<String> keywords) {
        return new StepBuilder("newsCollectStep", jobRepository).tasklet((contribution, context) -> {
            int saved = 0;
            for (String keyword : keywords) {
                if (keyword.isBlank()) continue;
                int n = newsService.crawl(keyword.trim());
                contribution.incrementReadCount();
                contribution.incrementWriteCount(n);
                saved += n;
            }
            log.info("[{}] 키워드 {}개, 새 뉴스 {}건 저장", JOB_NAME, keywords.size(), saved);
            return RepeatStatus.FINISHED;
        }, tx).build();
    }

    @Bean
    public Step newsCleanupStep(JobRepository jobRepository, PlatformTransactionManager tx, NewsDao newsDao,
            @Value("${mapmates.batch.news.retention-days}") int retentionDays) {
        return new StepBuilder("newsCleanupStep", jobRepository).tasklet((contribution, context) -> {
            int deleted = newsDao.deleteOlderThan(retentionDays);
            contribution.incrementWriteCount(deleted);
            log.info("[{}] {}일 지난 뉴스 {}건 삭제", JOB_NAME, retentionDays, deleted);
            return RepeatStatus.FINISHED;
        }, tx).build();
    }
}
