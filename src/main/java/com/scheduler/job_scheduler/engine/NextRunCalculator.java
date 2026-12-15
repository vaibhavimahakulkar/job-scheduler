package com.scheduler.job_scheduler.engine;
import com.scheduler.job_scheduler.model.Job;
import com.scheduler.job_scheduler.model.ScheduleType;
import org.springframework.stereotype.Component;
import java.time.Duration;
import java.time.LocalDateTime;

@Component
public class NextRunCalculator {

    public LocalDateTime calculateNext(Job job, LocalDateTime now) {
        if (job.getScheduleType() != ScheduleType.RECURRING) {
            return null;
        }
        Duration step = stepFor(job.getRepeatInterval());
        LocalDateTime next = job.getNextRunTime().plus(step);
        while (!next.isAfter(now)) {
            next = next.plus(step);
        }
        return next;
    }

    private Duration stepFor(String interval) {
        return switch (interval.toUpperCase()) {
            case "MINUTELY" -> Duration.ofMinutes(1);
            case "HOURLY" -> Duration.ofHours(1);
            case "DAILY" -> Duration.ofDays(1);
            case "WEEKLY" -> Duration.ofDays(7);
            default -> throw new IllegalArgumentException("Unknown interval: " + interval);
        };
    }
}