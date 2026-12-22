package com.ssafy.mapmates.batch;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.stereotype.Component;

import com.ssafy.mapmates.batch.AdminBatchJob.JobResult;
import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;

import lombok.extern.slf4j.Slf4j;

/**
 * 배치를 돌리고 실행 이력을 남긴다 (H4). 같은 배치는 한 번에 하나만 돈다.
 * 이력은 서버 메모리에 최근 200건만 둔다. 서버를 다시 켜면 비워진다 (이력 테이블은 ERD 에 없다).
 */
@Slf4j
@Component
public class BatchRunner {
    public static final int HISTORY_SIZE = 200;

    public enum Trigger { SCHEDULED, MANUAL }

    public enum Status { COMPLETED, FAILED }

    public record Execution(long executionId, String jobName, Trigger trigger, Status status, Instant startedAt,
            Instant endedAt, int processed, String summary, String errorMessage) {
    }

    private final AtomicLong seq = new AtomicLong();
    private final Deque<Execution> history = new ArrayDeque<>();
    private final Set<String> running = ConcurrentHashMap.newKeySet();

    /** 정해진 시각에 돌 때. 이미 돌고 있으면 이번 차례는 건너뛴다. 실패해도 예외를 밖으로 던지지 않는다. */
    public void runScheduled(AdminBatchJob job) {
        if (!running.add(job.name())) {
            log.warn("배치 {}: 이전 실행이 아직 끝나지 않아 이번 차례는 건너뛰어요", job.name());
            return;
        }
        execute(job, Trigger.SCHEDULED);
    }

    /** 관리자가 직접 돌릴 때 (H5). 이미 돌고 있으면 409. */
    public Execution runManual(AdminBatchJob job) {
        if (!running.add(job.name())) throw new ApiException(ErrorCode.BATCH_ALREADY_RUNNING);
        return execute(job, Trigger.MANUAL);
    }

    public boolean isRunning(String jobName) {
        return running.contains(jobName);
    }

    /** 최신순. jobName 이 있으면 그 배치만. */
    public synchronized List<Execution> executions(String jobName) {
        List<Execution> list = new ArrayList<>();
        for (Execution e : history) if (jobName == null || e.jobName().equals(jobName)) list.add(e);
        return list;
    }

    public synchronized Execution last(String jobName) {
        for (Execution e : history) if (e.jobName().equals(jobName)) return e;
        return null;
    }

    private Execution execute(AdminBatchJob job, Trigger trigger) {
        Instant started = Instant.now();
        Execution done;
        try {
            JobResult r = job.execute();
            done = new Execution(seq.incrementAndGet(), job.name(), trigger, Status.COMPLETED, started, Instant.now(),
                    r.processed(), r.summary(), null);
            if (r.processed() > 0 || trigger == Trigger.MANUAL) log.info("배치 {} ({}): {}", job.name(), trigger, r.summary());
        } catch (RuntimeException e) {
            log.error("배치 {} ({}) 실패", job.name(), trigger, e);
            done = new Execution(seq.incrementAndGet(), job.name(), trigger, Status.FAILED, started, Instant.now(),
                    0, null, e.getClass().getSimpleName() + ": " + e.getMessage());
        } finally {
            running.remove(job.name());
        }
        record(done);
        return done;
    }

    private synchronized void record(Execution e) {
        history.addFirst(e);
        while (history.size() > HISTORY_SIZE) history.removeLast();
    }
}
