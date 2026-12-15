package com.scheduler.job_scheduler.task;
import com.scheduler.job_scheduler.model.JobType;
import org.springframework.stereotype.Component;

@Component
public class TaskFactory {

    private final LogTask logTask;
    private final HttpCallTask httpCallTask;
    private final SimulatedTask simulatedTask;

    public TaskFactory(LogTask logTask, HttpCallTask httpCallTask, SimulatedTask simulatedTask) {
        this.logTask = logTask;
        this.httpCallTask = httpCallTask;
        this.simulatedTask = simulatedTask;
    }

    public JobTask getTask(JobType type) {
        return switch (type) {
            case LOG -> logTask;
            case HTTP_CALL -> httpCallTask;
            case SIMULATED -> simulatedTask;
        };
    }
}
