package com.scheduler.job_scheduler.task;
import org.springframework.stereotype.Component;
import java.util.concurrent.ThreadLocalRandom;

@Component
public class SimulatedTask implements JobTask {

    @Override
    public void execute(JobContext context) throws Exception {
        String[] parts = context.getJob().getPayload().split(",");
        int seconds = Integer.parseInt(parts[0].trim());
        int failPercent = Integer.parseInt(parts[1].trim());

        Thread.sleep(seconds * 1000L);

        if (ThreadLocalRandom.current().nextInt(100) < failPercent) {
            throw new RuntimeException("Simulated failure");
        }
    }
}
