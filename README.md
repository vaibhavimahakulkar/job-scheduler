# Job Scheduler

A job scheduler built with Java and Spring Boot. Users create jobs, the scheduler runs them on time, failed jobs are retried, and every run is saved with its result and error details.

This is a two-person resume project. The work is split between **Person A (engine)** and **Person B (API and platform)**.

## Status

**V1 is in progress.** Person A's half (the engine) is finished. Person B's half (the REST API) is next. V2 will be planned together after V1 is merged.

V1 is complete when a job can be created through the API, runs at its scheduled time, retries on failure, and its history and errors can be read through the API.

### Person A (engine): done

- [x] Project setup: Java 21, Spring Boot 4.2.0, Maven, PostgreSQL, private GitHub repo
- [x] Enums (`JobStatus`, `ScheduleType`, `JobType`) and entities (`Job`, `JobRun`)
- [x] Repositories: `JobRepository` and `JobRunRepository`
- [x] Job types `LOG`, `HTTP_CALL` and `SIMULATED`, plus `TaskFactory`
- [x] `NextRunCalculator`: one-time and recurring jobs (`MINUTELY`, `HOURLY`, `DAILY`, `WEEKLY`), missed runs are skipped
- [x] `JobExecutor`: status changes, up to 3 attempts, one `job_runs` row per attempt, stack trace saved on failure
- [x] `SchedulerLoop`: checks for due jobs every 5 seconds and skips paused jobs
- [x] `JobService.runNow(jobId)`
- [x] 12 unit tests (`mvn test`), and hand-tested with SQL inserts: one-time job, always-failing job, recurring job, pause

### Person B (API): left to do for V1

- [ ] Add a `controller` package, request/response classes (DTOs) and validation
- [ ] `POST /api/jobs`: create a job (set `next_run_time`, `created_at`, `updated_at`)
- [ ] `GET /api/jobs` (with optional status filter) and `GET /api/jobs/{id}`
- [ ] `PUT /api/jobs/{id}`: update name or schedule (recalculate `next_run_time`)
- [ ] `DELETE /api/jobs/{id}` (decide whether run history is kept or deleted)
- [ ] `POST /api/jobs/{id}/pause` and `POST /api/jobs/{id}/resume`
- [ ] `POST /api/jobs/{id}/run`: call `JobService.runNow`
- [ ] `GET /api/jobs/{id}/runs` and `GET /api/runs/{runId}`: history and error logs
- [ ] Global exception handler (404 for not found, 409 for already running, clean validation errors)
- [ ] Tests for the service and controller logic (add the `spring-boot-starter-webmvc-test` dependency)
- [ ] Add a Progress log entry in the plan document, then tag `v1.0` on GitHub

Details for each endpoint are in the "Next: V1 REST API" section below.

### V2

Not planned yet. Person A and Person B will discuss V2 after V1 is merged. A first list of ideas is in the Roadmap section.

## Tech stack

- Java 21
- Spring Boot 4.2.0 (Maven)
- Spring Web MVC (`spring-boot-starter-webmvc`)
- Spring Data JPA with Hibernate
- PostgreSQL
- Bean Validation (`spring-boot-starter-validation`)
- JUnit 5, Mockito and AssertJ for tests

## Project structure

Base package: `com.scheduler.job_scheduler`

```
src/main/java/com/scheduler/job_scheduler
├── JobSchedulerApplication.java   # main class, has @EnableScheduling
├── model          # entities and enums (shared by A and B)
│   ├── Job.java
│   ├── JobRun.java
│   ├── JobStatus.java        # PENDING, RUNNING, SUCCESS, FAILED
│   ├── ScheduleType.java     # ONE_TIME, RECURRING
│   └── JobType.java          # LOG, HTTP_CALL, SIMULATED
├── repository     # Spring Data JPA interfaces
│   ├── JobRepository.java
│   └── JobRunRepository.java
├── task           # what a job actually does
│   ├── JobTask.java          # interface: execute(JobContext)
│   ├── JobContext.java       # wraps the Job being run
│   ├── LogTask.java
│   ├── HttpCallTask.java
│   ├── SimulatedTask.java
│   └── TaskFactory.java      # picks the task for a JobType
├── engine         # the scheduler itself
│   ├── SchedulerLoop.java    # runs every 5 seconds, finds due jobs
│   ├── JobExecutor.java      # runs one job, retries, saves history
│   └── NextRunCalculator.java
└── service
    └── JobService.java       # runNow(jobId)

src/test/java/com/scheduler/job_scheduler
├── engine/NextRunCalculatorTest.java   # 4 tests
├── engine/JobExecutorTest.java         # 5 tests
└── task/TaskTests.java                 # 3 tests
```

Ownership: Person A works in `engine`, `task` and `repository`. Person B works in a new `controller` package, plus DTOs, validation and error handling. The `model` package is shared, so changes to it need approval from both people in the pull request.

## Data model

### Table `jobs` (entity `Job`)

| Column | Type | Notes |
| --- | --- | --- |
| id | bigint | primary key, generated |
| name | text | |
| type | text | enum `JobType` |
| payload | text | plain text, format depends on the job type (see below) |
| schedule_type | text | enum `ScheduleType` |
| repeat_interval | text | `MINUTELY`, `HOURLY`, `DAILY` or `WEEKLY`; used only for recurring jobs |
| next_run_time | timestamp | when the job is due next; null means it will not run again |
| status | text | enum `JobStatus`, shows the result of the latest run |
| paused | boolean | paused jobs are skipped by the scheduler |
| created_at | timestamp | not set automatically yet, the API must set it |
| updated_at | timestamp | set by the executor after runs, the API must set it on create and update |

### Table `job_runs` (entity `JobRun`)

One row per attempt. A job that is retried twice has three rows.

| Column | Type | Notes |
| --- | --- | --- |
| id | bigint | primary key, generated |
| job_id | bigint | the job this attempt belongs to (plain id, no foreign key yet) |
| attempt | int | 1, 2 or 3 |
| status | text | `RUNNING`, `SUCCESS` or `FAILED` |
| start_time | timestamp | |
| end_time | timestamp | |
| result | text | `Completed` or `Failed` |
| error_message | text | full stack trace when the attempt failed |

The database schema is created by Hibernate (`spring.jpa.hibernate.ddl-auto=update`). Flyway or Liquibase migrations have not been added.

## How the engine works

1. **`SchedulerLoop`** runs with `@Scheduled(fixedDelay = 5000)`. Each time, it calls
   `JobRepository.findByPausedFalseAndStatusNotAndNextRunTimeLessThanEqual(RUNNING, now)`,
   which returns jobs that are not paused, not currently running, and due now or earlier.
   Jobs with a null `next_run_time` are never returned. Each job is passed to the executor inside a `try/catch`, so one broken job does not stop the others.
2. **`JobExecutor.execute(job, scheduledRun)`** sets the job to `RUNNING`, then makes up to **3 attempts**, waiting **2 seconds** between attempts (`MAX_ATTEMPTS` and `RETRY_WAIT_MS` constants at the top of the class). Every attempt saves its own `job_runs` row, with the stack trace on failure. If any attempt succeeds, the job ends as `SUCCESS`, and if all three fail it ends as `FAILED`.
3. If `scheduledRun` is true, the executor sets the job's next run time using `NextRunCalculator`. If it is false (a "run now"), the schedule is left unchanged.
4. **`NextRunCalculator.calculateNext(job, now)`** returns `null` for one-time jobs. For recurring jobs it adds the interval to the last due time, and keeps adding until the result is in the future, so missed runs (for example while the app was off) are skipped, not replayed. An unknown interval throws `IllegalArgumentException`.
5. **`JobService.runNow(jobId)`** loads the job and runs it immediately with `scheduledRun = false`. It throws `IllegalArgumentException` if the job does not exist and `IllegalStateException` if it is already `RUNNING`. In V1 it blocks until the job finishes.

The scheduler picks jobs by `next_run_time` and `paused`, never by `status`. `status` only reports the latest run.

### Job types and payload formats

| Type | Payload | Behaviour |
| --- | --- | --- |
| `LOG` | the message to print | logs the message |
| `HTTP_CALL` | a URL | sends a GET request, fails if the response is not 2xx |
| `SIMULATED` | `seconds,failPercent`, for example `3,50` | waits that many seconds, then fails randomly with that percent chance. Used to test retries |

To add a new job type: add a value to `JobType`, write a class that implements `JobTask`, and add it to `TaskFactory`.

## Setup

1. Install JDK 21 and PostgreSQL.
2. Create a database named `jobscheduler`.
3. Create `src/main/resources/application-local.properties` with your own details. This file is in `.gitignore`, so it is never committed:

```
spring.datasource.url=jdbc:postgresql://localhost:5432/jobscheduler
spring.datasource.username=postgres
spring.datasource.password=YOUR_PASSWORD
spring.jpa.hibernate.ddl-auto=update
```

`application.properties` loads it with
`spring.config.import=optional:classpath:application-local.properties`.

4. Run `JobSchedulerApplication`. The server starts on port 8080, and the `jobs` and `job_runs` tables are created on first start.
5. Run the tests with `mvn test`.

## Trying the engine by hand

There is no API yet, so insert jobs with SQL while the app is running.

One-time log job, due immediately:

```sql
INSERT INTO jobs (name, type, payload, schedule_type, repeat_interval, next_run_time, status, paused, created_at, updated_at)
VALUES ('Test log once', 'LOG', 'Hello from the scheduler', 'ONE_TIME', NULL, now(), 'PENDING', false, now(), now());
```

Job that always fails, to see 3 attempts in `job_runs`:

```sql
INSERT INTO jobs (name, type, payload, schedule_type, repeat_interval, next_run_time, status, paused, created_at, updated_at)
VALUES ('Test always fails', 'SIMULATED', '1,100', 'ONE_TIME', NULL, now(), 'PENDING', false, now(), now());
```

Recurring job, every minute:

```sql
INSERT INTO jobs (name, type, payload, schedule_type, repeat_interval, next_run_time, status, paused, created_at, updated_at)
VALUES ('Test every minute', 'LOG', 'Tick', 'RECURRING', 'MINUTELY', now(), 'PENDING', false, now(), now());
```

Pause or resume a job: `UPDATE jobs SET paused = true WHERE name = 'Test every minute';`

Check results with `SELECT * FROM jobs;` and `SELECT * FROM job_runs ORDER BY id;`.

## Next: V1 REST API (Person B)

Planned endpoints, all under `/api/jobs`:

| Method | Path | Purpose |
| --- | --- | --- |
| POST | `/api/jobs` | create a job |
| GET | `/api/jobs` | list jobs (optional filter by status) |
| GET | `/api/jobs/{id}` | job details |
| PUT | `/api/jobs/{id}` | update name or schedule |
| DELETE | `/api/jobs/{id}` | delete a job |
| POST | `/api/jobs/{id}/pause` | set `paused = true` |
| POST | `/api/jobs/{id}/resume` | set `paused = false` and recalculate the next run time |
| POST | `/api/jobs/{id}/run` | call `JobService.runNow(id)` |
| GET | `/api/jobs/{id}/runs` | run history, use `JobRunRepository.findByJobIdOrderByStartTimeDesc` |
| GET | `/api/runs/{runId}` | one run with its error message |

Things the API must handle, because the engine expects them:

- **Create:** status is `PENDING` by default. `next_run_time` **must be set** to the first run time, or the job never runs. For recurring jobs, `repeat_interval` must be one of `MINUTELY`, `HOURLY`, `DAILY`, `WEEKLY`. Set `created_at` and `updated_at`.
- **Update:** if the schedule changes, recalculate `next_run_time`, and set `updated_at`.
- **Delete:** decide whether to keep or delete the job's `job_runs` rows. There is no foreign key yet.
- **Validation:** reject unknown intervals, missing payloads, and malformed `SIMULATED` payloads before saving.
- **Errors:** map `IllegalArgumentException` (not found) to 404 and `IllegalStateException` (already running) to 409 in a global exception handler.
- **Do not** change the status or `next_run_time` of a job whose status is `RUNNING`.

## Roadmap

**V2 (to be discussed after V1 is merged; these are only first ideas):** cron expressions, job priority, thread pool, timeout, job dependencies, failure notification (log, then email), JWT login with per-user jobs. Running several workers against one database needs safe job claiming (`SELECT ... FOR UPDATE SKIP LOCKED`).

**Stretch:** React dashboard, Docker and docker-compose, Swagger (springdoc-openapi), more unit tests.

## Known limitations (V1 engine)

- Jobs run one at a time on a single scheduler thread, so a long job (or the 2-second retry wait) delays other due jobs. The V2 thread pool fixes this.
- `runNow` blocks until the job finishes.
- There is no job timeout yet, so a hanging job blocks the scheduler.
- `job_runs.job_id` is a plain number with no foreign key.
- The payload is plain text, not JSON.
- Not safe to run two copies of the app against the same database yet.

## Notes for contributors and AI assistants

- This project uses **Spring Boot 4**, so code written for Spring Boot 3 may not compile. The web starter is `spring-boot-starter-webmvc`, not `spring-boot-starter-web`. Jackson 3 moved its core packages to `tools.jackson`. Test annotations changed too (`@MockitoBean` replaces `@MockBean`). Controller tests need the `spring-boot-starter-webmvc-test` dependency, which is not in `pom.xml` yet.
- Use `jakarta.*` imports, not `javax.*`.
- Use constructor injection, as in the existing classes.
- Keep Person A and Person B code in their own packages to avoid merge conflicts. Open a pull request for every change, and ask for the other person's review on anything that touches `model`.
- Never commit `application-local.properties` or any password.
- Run `mvn test` before opening a pull request.
- After each work session, add a row to the Progress log in the shared plan document.