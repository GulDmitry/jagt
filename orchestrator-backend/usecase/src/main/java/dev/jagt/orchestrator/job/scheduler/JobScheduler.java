package dev.jagt.orchestrator.job.scheduler;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import dev.jagt.orchestrator.job.JobSource;
import dev.jagt.orchestrator.job.ScheduledJob;
import dev.jagt.orchestrator.port.PortFailure;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;

/**
 * Every {@link ScheduledJob} there is, each on the shared scheduler. A job never runs concurrently
 * with itself, and a run that throws is booked against that job alone.
 */
@Component
@Slf4j
public class JobScheduler {

  private final Map<String, ScheduledJob> registered = new LinkedHashMap<>();
  private final Map<String, JobRun> runs = new LinkedHashMap<>();
  private final TaskScheduler scheduler;
  private final JobRunner runner;
  private volatile boolean ready;

  public JobScheduler(Catalog catalog, TaskScheduler scheduler, JobRunner runner) {
    this.scheduler = scheduler;
    this.runner = runner;
    catalog.all().forEach(this::register);
  }

  private void register(ScheduledJob job) {
    if (job.id() == null || job.id().isBlank()) {
      throw new IllegalStateException(job.getClass().getSimpleName() + " declares no id");
    }
    if (registered.put(job.id(), job) != null) {
      throw new IllegalStateException("Two jobs declare the id '" + job.id() + "'");
    }
    runs.put(job.id(), new JobRun(new JobFailures(log)));
  }

  /** {@code now} is passed in so a report reads the clock once, outside. */
  public List<Status> statuses(long now) {
    return registered.values().stream()
        .map(job -> Objects.requireNonNull(runs.get(job.id())).status(job, now, every(job)))
        .toList();
  }

  /**
   * The last interval a job named stands in for one it cannot: a report answers for all of them.
   */
  private @Nullable Duration every(ScheduledJob job) {
    try {
      return job.every();
    } catch (PortFailure _) {
      return Objects.requireNonNull(runs.get(job.id())).cadence().lastEvery();
    }
  }

  public Summary summary(long now) {
    List<Status> all = statuses(now);
    return new Summary(
        all.size(),
        all.stream()
            .map(Status::nextRunAt)
            .filter(Objects::nonNull)
            .min(Long::compareTo)
            .orElse(null),
        all.stream()
            .filter(status -> status.lastError() != null)
            .map(status -> status.id() + ": " + status.lastError())
            .toList());
  }

  public void runNow(String id) {
    JobRun run = runs.get(id);
    if (run == null) {
      throw new IllegalArgumentException(
          "No job '" + id + "' — `jobs` lists them: " + String.join(", ", runs.keySet()));
    }
    if (run.isRunning()) {
      throw new IllegalStateException("'" + id + "' is running now");
    }
    synchronized (run) {
      run.cadence().due();
      if (ready) {
        run.cancel();
        schedule(Objects.requireNonNull(registered.get(id)));
      }
    }
  }

  @EventListener(ApplicationReadyEvent.class)
  public void start() {
    ready = true;
    registered.values().forEach(this::schedule);
  }

  private void schedule(ScheduledJob job) {
    JobRun run = Objects.requireNonNull(runs.get(job.id()));
    run.scheduled(
        scheduler.schedule(runner.guarded(job, run), context -> runner.next(job, run, context)));
  }

  public record Status(
      String id,
      String describe,
      @Nullable Duration every,
      @JsonUnwrapped Last last,
      @Nullable Long nextRunAt,
      boolean running,
      String serves,
      @Nullable String cron) {

    public @Nullable Long lastStartedAt() {
      return last.lastStartedAt();
    }

    public @Nullable String lastError() {
      return last.lastError();
    }

    public @Nullable String summary() {
      return last.summary();
    }

    /** What the last run left: when it began, why it failed, and what it had to show. */
    public record Last(
        @Nullable Long lastStartedAt, @Nullable String lastError, @Nullable String summary) {}
  }

  /**
   * {@code nextRunAt} is the soonest run of any job, or null when nothing is scheduled; {@code
   * failing} says each job whose last run threw or booked a handled failure, with its cause.
   */
  public record Summary(int count, @Nullable Long nextRunAt, List<String> failing) {}

  /** The declared jobs and those each {@link JobSource} holds. */
  @Component
  public static class Catalog {

    private final List<ScheduledJob> all;

    public Catalog(List<ScheduledJob> declared, List<JobSource> sources) {
      all = new ArrayList<>(declared);
      sources.forEach(source -> all.addAll(source.jobs()));
    }

    List<ScheduledJob> all() {
      return List.copyOf(all);
    }
  }
}
