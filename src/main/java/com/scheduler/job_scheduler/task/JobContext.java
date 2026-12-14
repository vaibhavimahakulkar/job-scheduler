package com.scheduler.job_scheduler.task;
import com.scheduler.job_scheduler.model.Job;

public class JobContext {

    private final Job job;

    public JobContext(Job job) {
        this.job = job;
    }

    public Job getJob() {
        return job;
    }
}