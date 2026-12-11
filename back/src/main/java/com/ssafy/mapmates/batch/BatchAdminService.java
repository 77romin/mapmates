package com.ssafy.mapmates.batch;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobInstance;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.ssafy.mapmates.common.ApiException;

import lombok.extern.slf4j.Slf4j;

/** 관리자 화면용: 배치 작업 목록과 최근 실행 이력, 수동 실행 */
@Service
@Slf4j
public class BatchAdminService {
    /** 화면에 보여 줄 작업 이름과 설명 */
    private static final Map<String, String[]> DESCRIPTIONS = Map.of(
            NewsCollectJobConfig.JOB_NAME, new String[] { "여행 뉴스 수집", "뉴스 탭 키워드를 미리 모으고 30일 지난 뉴스를 지웁니다." },
            AttractionEnrichJobConfig.JOB_NAME, new String[] { "관광지 정보 보강", "사진이나 소개 글이 빈 관광지를 채웁니다. 국내는 관광공사 API, 해외는 OpenTripMap과 한국어 위키백과를 씁니다." },
            OverseasImportJobConfig.JOB_NAME, new String[] { "해외 관광지 수집", "해외 도시별 관광지를 OpenTripMap 에서 받아 저장합니다." },
            MateAutoCloseJobConfig.JOB_NAME, new String[] { "모집 자동 마감", "여행 시작일이 지난 메이트 모집글을 마감합니다." });

    private final JobRepository jobRepository;
    private final BatchRunner batchRunner;
    private final TaskExecutor executor = new SimpleAsyncTaskExecutor("batch-manual-");

    public BatchAdminService(JobRepository jobRepository, BatchRunner batchRunner) {
        this.jobRepository = jobRepository;
        this.batchRunner = batchRunner;
    }

    public List<Map<String, Object>> jobs() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (String name : batchRunner.jobNames()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", name);
            String[] d = DESCRIPTIONS.getOrDefault(name, new String[] { name, "" });
            m.put("title", d[0]);
            m.put("description", d[1]);
            m.put("running", !jobRepository.findRunningJobExecutions(name).isEmpty());
            List<Map<String, Object>> last = executions(name, 1);
            m.put("lastExecution", last.isEmpty() ? null : last.get(0));
            list.add(m);
        }
        return list;
    }

    /** jobName 이 없으면 모든 작업의 최근 실행을 시간 역순으로 */
    public List<Map<String, Object>> executions(String jobName, int size) {
        size = Math.max(1, Math.min(size, 100));
        List<String> names = jobName == null || jobName.isBlank() ? batchRunner.jobNames() : List.of(jobName);
        List<JobExecution> all = new ArrayList<>();
        for (String name : names) {
            for (JobInstance instance : jobRepository.getJobInstances(name, 0, size)) {
                all.addAll(jobRepository.getJobExecutions(instance));
            }
        }
        return all.stream().sorted(Comparator.comparing(JobExecution::getId).reversed()).limit(size).map(this::toMap).toList();
    }

    /** 수동 실행. 오래 걸릴 수 있어 별도 스레드에서 돌리고 바로 응답한다. */
    public void runAsync(String jobName) {
        if (!batchRunner.jobNames().contains(jobName)) throw ApiException.notFound("배치 작업을 찾을 수 없습니다: " + jobName);
        if (!jobRepository.findRunningJobExecutions(jobName).isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "이미 실행 중인 작업입니다.");
        }
        executor.execute(() -> {
            try {
                batchRunner.run(jobName, BatchRunner.TRIGGER_MANUAL);
            } catch (Exception e) {
                log.warn("수동 실행 실패: {}", e.getMessage());
            }
        });
    }

    private Map<String, Object> toMap(JobExecution e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("jobName", e.getJobInstance().getJobName());
        m.put("status", e.getStatus().name());
        m.put("exitCode", e.getExitStatus().getExitCode());
        m.put("exitMessage", shorten(e.getExitStatus().getExitDescription()));
        m.put("trigger", e.getJobParameters().getString("trigger"));
        m.put("startTime", e.getStartTime());
        m.put("endTime", e.getEndTime());
        List<Map<String, Object>> steps = new ArrayList<>();
        for (StepExecution s : e.getStepExecutions()) {
            Map<String, Object> sm = new LinkedHashMap<>();
            sm.put("name", s.getStepName());
            sm.put("status", s.getStatus().name());
            sm.put("readCount", s.getReadCount());
            sm.put("writeCount", s.getWriteCount());
            sm.put("skipCount", s.getSkipCount());
            steps.add(sm);
        }
        m.put("steps", steps);
        return m;
    }

    private static String shorten(String s) {
        if (s == null || s.isBlank()) return null;
        return s.length() > 300 ? s.substring(0, 300) + "…" : s;
    }
}
