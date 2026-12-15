package com.scheduler.job_scheduler.engine;
import com.scheduler.job_scheduler.model.Job;
import com.scheduler.job_scheduler.model.JobStatus;
import com.scheduler.job_scheduler.model.JobType;
import com.scheduler.job_scheduler.model.ScheduleType;
import com.scheduler.job_scheduler.repository.JobRepository;
import com.scheduler.job_scheduler.repository.JobRunRepository;
import com.scheduler.job_scheduler.task.JobContext;
import com.scheduler.job_scheduler.task.JobTask;
import com.scheduler.job_scheduler.task.TaskFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobExecutorTest {

    @Mock private JobRepository jobRepository;
    @Mock private JobRunRepository jobRunRepository;
    @Mock private TaskFactory taskFactory;
    @Mock private JobTask task;

    private JobExecutor executor;

    @BeforeEach
    void setUp() {
        when(taskFactory.getTask(JobType.LOG)).thenReturn(task);
        executor = new JobExecutor(jobRepository, jobRunRepository, taskFactory, new NextRunCalculator());
    }

    private Job oneTimeJob() {
        Job job = new Job();
        job.setId(1L);
        job.setName("test job");
        job.setType(JobType.LOG);
        job.setScheduleType(ScheduleType.ONE_TIME);
        job.setNextRunTime(LocalDateTime.of(2026, 12, 15, 10, 0));
        return job;
    }

    @Test
    void successfulJobRunsOnceAndIsMarkedSuccess() throws Exception {
        Job job = oneTimeJob();

        executor.execute(job, true);

        verify(task, times(1)).execute(any(JobContext.class));
        assertThat(job.getStatus()).isEqualTo(JobStatus.SUCCESS);
    }

    @Test
    void failingJobIsTriedThreeTimesThenFailed() throws Exception {
        Job job = oneTimeJob();
        doThrow(new RuntimeException("boom")).when(task).execute(any(JobContext.class));

        executor.execute(job, true);

        verify(task, times(3)).execute(any(JobContext.class));
        assertThat(job.getStatus()).isEqualTo(JobStatus.FAILED);
    }

    @Test
    void jobThatFailsOnceThenSucceedsEndsAsSuccess() throws Exception {
        Job job = oneTimeJob();
        doThrow(new RuntimeException("boom")).doNothing().when(task).execute(any(JobContext.class));

        executor.execute(job, true);

        verify(task, times(2)).execute(any(JobContext.class));
        assertThat(job.getStatus()).isEqualTo(JobStatus.SUCCESS);
    }

    @Test
    void runNowDoesNotChangeTheSchedule() {
        Job job = oneTimeJob();
        job.setScheduleType(ScheduleType.RECURRING);
        job.setRepeatInterval("HOURLY");
        LocalDateTime scheduled = job.getNextRunTime();

        executor.execute(job, false);

        assertThat(job.getNextRunTime()).isEqualTo(scheduled);
    }

    @Test
    void scheduledOneTimeJobHasNoNextRunAfterwards() {
        Job job = oneTimeJob();

        executor.execute(job, true);

        assertThat(job.getNextRunTime()).isNull();
    }
}