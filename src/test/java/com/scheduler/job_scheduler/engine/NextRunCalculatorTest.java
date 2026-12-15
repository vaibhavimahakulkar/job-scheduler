package com.scheduler.job_scheduler.engine;
import com.scheduler.job_scheduler.model.Job;
import com.scheduler.job_scheduler.model.ScheduleType;
import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NextRunCalculatorTest {

    private final NextRunCalculator calculator = new NextRunCalculator();

    private Job recurringJob(String interval, LocalDateTime nextRun) {
        Job job = new Job();
        job.setScheduleType(ScheduleType.RECURRING);
        job.setRepeatInterval(interval);
        job.setNextRunTime(nextRun);
        return job;
    }

    @Test
    void oneTimeJobHasNoNextRun() {
        Job job = new Job();
        job.setScheduleType(ScheduleType.ONE_TIME);
        job.setNextRunTime(LocalDateTime.of(2026, 12, 15, 10, 0));

        assertThat(calculator.calculateNext(job, LocalDateTime.of(2026, 12, 15, 10, 0, 5))).isNull();
    }

    @Test
    void hourlyJobMovesOneHourAhead() {
        Job job = recurringJob("HOURLY", LocalDateTime.of(2026, 12, 15, 10, 0));

        LocalDateTime next = calculator.calculateNext(job, LocalDateTime.of(2026, 12, 15, 10, 0, 5));

        assertThat(next).isEqualTo(LocalDateTime.of(2026, 12, 15, 11, 0));
    }

    @Test
    void missedRunsAreSkipped() {
        Job job = recurringJob("HOURLY", LocalDateTime.of(2026, 12, 15, 10, 0));

        LocalDateTime next = calculator.calculateNext(job, LocalDateTime.of(2026, 12, 15, 12, 30));

        assertThat(next).isEqualTo(LocalDateTime.of(2026, 12, 15, 13, 0));
    }

    @Test
    void unknownIntervalThrowsAnError() {
        Job job = recurringJob("YEARLY", LocalDateTime.of(2026, 12, 15, 10, 0));

        assertThrows(IllegalArgumentException.class,
                () -> calculator.calculateNext(job, LocalDateTime.of(2026, 12, 15, 10, 0, 5)));
    }
}