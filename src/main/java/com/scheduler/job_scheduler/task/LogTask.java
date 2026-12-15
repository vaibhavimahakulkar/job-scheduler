package com.scheduler.job_scheduler.task;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class LogTask implements JobTask {

    private static final Logger log = LoggerFactory.getLogger(LogTask.class);

    @Override
    public void execute(JobContext context) {
        log.info("LOG job '{}': {}", context.getJob().getName(), context.getJob().getPayload());
    }
}
