package com.scheduler.job_scheduler.repository;
import com.scheduler.job_scheduler.model.JobRun;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface JobRunRepository extends JpaRepository<JobRun, Long> {

    List<JobRun> findByJobIdOrderByStartTimeDesc(Long jobId);
}
