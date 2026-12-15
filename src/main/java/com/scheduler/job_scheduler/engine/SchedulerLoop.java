package com.scheduler.job_scheduler.engine;
import com.scheduler.job_scheduler.model.Job;
import com.scheduler.job_scheduler.model.JobStatus;
import com.scheduler.job_scheduler.repository.JobRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.LocalDateTime;
import java.util.List;

@Component
public class SchedulerLoop {

    private static final Logger log = LoggerFactory.getLogger(SchedulerLoop.class);

    private final JobRepository jobRepository;
    private final JobExecutor jobExecutor;

    public SchedulerLoop(JobRepository jobRepository, JobExecutor jobExecutor) {
        this.jobRepository = jobRepository;
        this.jobExecutor = jobExecutor;
    }

    @Scheduled(fixedDelay = 5000)
    public void checkDueJobs() {
        List<Job> dueJobs = jobRepository
                .findByPausedFalseAndStatusNotAndNextRunTimeLessThanEqual(
                        JobStatus.RUNNING, LocalDateTime.now());

        for (Job job : dueJobs) {
            try {
                log.info("Running job {} ({})", job.getId(), job.getName());
                jobExecutor.execute(job, true);
            } catch (Exception e) {
                log.error("Job {} could not be started", job.getId(), e);
            }
        }
    }
}