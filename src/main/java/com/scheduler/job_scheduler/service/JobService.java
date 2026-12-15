package com.scheduler.job_scheduler.service;

import com.scheduler.job_scheduler.engine.JobExecutor;
import com.scheduler.job_scheduler.model.Job;
import com.scheduler.job_scheduler.model.JobStatus;
import com.scheduler.job_scheduler.repository.JobRepository;
import org.springframework.stereotype.Service;

@Service
public class JobService {

    private final JobRepository jobRepository;
    private final JobExecutor jobExecutor;

    public JobService(JobRepository jobRepository, JobExecutor jobExecutor) {
        this.jobRepository = jobRepository;
        this.jobExecutor = jobExecutor;
    }

    public void runNow(Long jobId) {
        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException("Job not found: " + jobId));

        if (job.getStatus() == JobStatus.RUNNING) {
            throw new IllegalStateException("Job is already running: " + jobId);
        }

        jobExecutor.execute(job, false);
    }
}