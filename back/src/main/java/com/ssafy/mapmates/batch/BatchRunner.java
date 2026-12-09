package com.ssafy.mapmates.batch;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.stereotype.Component;

import com.ssafy.mapmates.common.ApiException;

import lombok.extern.slf4j.Slf4j;

/** 이름으로 배치 Job 을 실행한다. 스케줄러와 (이후) 관리자 화면이 함께 쓴다. */
@Component
@Slf4j
public class BatchRunner {
    public static final String TRIGGER_SCHEDULE = "SCHEDULE";
    public static final String TRIGGER_MANUAL = "MANUAL";

    private final JobOperator jobOperator;
    private final Map<String, Job> jobs;

    public BatchRunner(JobOperator jobOperator, List<Job> jobs) {
        this.jobOperator = jobOperator;
        this.jobs = jobs.stream().collect(Collectors.toMap(Job::getName, Function.identity()));
    }

    public List<String> jobNames() {
        return jobs.keySet().stream().sorted().toList();
    }

    /** 실행 시각과 실행 방식(SCHEDULE/MANUAL)을 파라미터로 넣어 매번 새 JobInstance 로 실행한다. */
    public JobExecution run(String jobName, String trigger) {
        Job job = jobs.get(jobName);
        if (job == null) throw ApiException.notFound("배치 작업을 찾을 수 없습니다: " + jobName);
        JobParameters params = new JobParametersBuilder()
                .addLong("requestedAt", System.currentTimeMillis())
                .addString("trigger", trigger, false)
                .toJobParameters();
        try {
            JobExecution execution = jobOperator.start(job, params);
            log.info("배치 {} 종료: {} ({})", jobName, execution.getStatus(), trigger);
            return execution;
        } catch (Exception e) {
            log.error("배치 {} 실행 실패: {}", jobName, e.getMessage(), e);
            throw new IllegalStateException("배치 실행 실패: " + jobName, e);
        }
    }
}
