package com.ssafy.mapmates.batch;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

import com.ssafy.mapmates.dao.MateDao;

import lombok.extern.slf4j.Slf4j;

/**
 * 메이트 모집 자동 마감 배치.
 * 여행 시작일이 지난 플랜의 모집글 중 아직 OPEN 인 것을 CLOSED 로 바꾼다.
 * (정원이 차서 마감되는 경우는 신청 수락 시점에 MateService 가 이미 처리한다)
 */
@Configuration
@Slf4j
public class MateAutoCloseJobConfig {
    public static final String JOB_NAME = "mateAutoCloseJob";

    @Bean
    public Job mateAutoCloseJob(JobRepository jobRepository, Step mateAutoCloseStep) {
        return new JobBuilder(JOB_NAME, jobRepository).start(mateAutoCloseStep).build();
    }

    @Bean
    public Step mateAutoCloseStep(JobRepository jobRepository, PlatformTransactionManager tx, MateDao mateDao) {
        return new StepBuilder("mateAutoCloseStep", jobRepository).tasklet((contribution, context) -> {
            int closed = mateDao.closeStarted();
            contribution.incrementWriteCount(closed);
            log.info("[{}] 여행 시작일이 지난 모집글 {}건 마감", JOB_NAME, closed);
            return RepeatStatus.FINISHED;
        }, tx).build();
    }
}
