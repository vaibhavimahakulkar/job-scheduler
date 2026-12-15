package com.scheduler.job_scheduler.task;
import com.scheduler.job_scheduler.model.Job;
import com.scheduler.job_scheduler.model.JobType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TaskTests {

    private JobContext contextWith(JobType type, String payload) {
        Job job = new Job();
        job.setName("test");
        job.setType(type);
        job.setPayload(payload);
        return new JobContext(job);
    }

    @Test
    void simulatedTaskWithZeroFailPercentSucceeds() {
        SimulatedTask task = new SimulatedTask();

        assertDoesNotThrow(() -> task.execute(contextWith(JobType.SIMULATED, "0,0")));
    }

    @Test
    void simulatedTaskWithFullFailPercentFails() {
        SimulatedTask task = new SimulatedTask();

        assertThrows(RuntimeException.class,
                () -> task.execute(contextWith(JobType.SIMULATED, "0,100")));
    }

    @Test
    void taskFactoryPicksTheRightTask() {
        LogTask logTask = new LogTask();
        HttpCallTask httpTask = new HttpCallTask();
        SimulatedTask simulatedTask = new SimulatedTask();
        TaskFactory factory = new TaskFactory(logTask, httpTask, simulatedTask);

        assertThat(factory.getTask(JobType.LOG)).isSameAs(logTask);
        assertThat(factory.getTask(JobType.HTTP_CALL)).isSameAs(httpTask);
        assertThat(factory.getTask(JobType.SIMULATED)).isSameAs(simulatedTask);
    }
}