package com.scheduler.job_scheduler.task;

public interface JobTask {

    void execute(JobContext context) throws Exception;
}
