package com.scheduler.job_scheduler.engine;

import com.scheduler.job_scheduler.model.Job;
import com.scheduler.job_scheduler.model.JobRun;
import com.scheduler.job_scheduler.model.JobStatus;
import com.scheduler.job_scheduler.repository.JobRepository;
import com.scheduler.job_scheduler.repository.JobRunRepository;
import com.scheduler.job_scheduler.task.JobContext;
import com.scheduler.job_scheduler.task.TaskFactory;
import org.springframework.stereotype.Component;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.LocalDateTime;

@Component
public class JobExecutor {

    private static final int MAX_ATTEMPTS = 3;
    private static final long RETRY_WAIT_MS = 2000;

    private final JobRepository jobRepository;
    private final JobRunRepository jobRunRepository;
    private final TaskFactory taskFactory;
    private final NextRunCalculator calculator;

    public JobExecutor(JobRepository jobRepository,
                       JobRunRepository jobRunRepository,
                       TaskFactory taskFactory,
                       NextRunCalculator calculator) {
        this.jobRepository = jobRepository;
        this.jobRunRepository = jobRunRepository;
        this.taskFactory = taskFactory;
        this.calculator = calculator;
    }

    public void execute(Job job, boolean scheduledRun) {
        job.setStatus(JobStatus.RUNNING);
        job.setUpdatedAt(LocalDateTime.now());
        jobRepository.save(job);

        JobStatus finalStatus = JobStatus.FAILED;

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            boolean success = runOnce(job, attempt);
            if (success) {
                finalStatus = JobStatus.SUCCESS;
                break;
            }
            if (attempt < MAX_ATTEMPTS) {
                try {
                    Thread.sleep(RETRY_WAIT_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }

        LocalDateTime end = LocalDateTime.now();
        job.setStatus(finalStatus);
        if (scheduledRun) {
            job.setNextRunTime(calculator.calculateNext(job, end));
        }
        job.setUpdatedAt(end);
        jobRepository.save(job);
    }

    private boolean runOnce(Job job, int attempt) {
        JobRun run = new JobRun();
        run.setJobId(job.getId());
        run.setAttempt(attempt);
        run.setStatus(JobStatus.RUNNING);
        run.setStartTime(LocalDateTime.now());
        jobRunRepository.save(run);

        boolean success;
        try {
            taskFactory.getTask(job.getType()).execute(new JobContext(job));
            run.setStatus(JobStatus.SUCCESS);
            run.setResult("Completed");
            success = true;
        } catch (Exception e) {
            run.setStatus(JobStatus.FAILED);
            run.setResult("Failed");
            run.setErrorMessage(stackTrace(e));
            success = false;
        }

        run.setEndTime(LocalDateTime.now());
        jobRunRepository.save(run);
        return success;
    }

    private String stackTrace(Exception e) {
        StringWriter writer = new StringWriter();
        e.printStackTrace(new PrintWriter(writer));
        return writer.toString();
    }
}