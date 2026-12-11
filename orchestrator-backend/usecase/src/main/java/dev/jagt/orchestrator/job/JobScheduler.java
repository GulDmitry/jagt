package dev.jagt.orchestrator.job;

import dev.jagt.orchestrator.port.assistant.AssistantUnavailable;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.WindowsUnreadable;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.board.BoardStop;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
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
import org.springframework.scheduling.TriggerContext;
import org.springframework.stereotype.Component;

/**
 * Every {@link BackgroundJob} there is, each on the shared scheduler. A job never runs concurrently
 * with itself, and a run that throws is booked against that job alone.
 */
@Component
@Slf4j
public class JobScheduler {

  private static final Duration RETRY = Duration.ofSeconds(1);

  private final Map<String, BackgroundJob> registered = new LinkedHashMap<>();
  private final Map<String, JobRun> runs = new LinkedHashMap<>();
  private final TaskScheduler scheduler;
  private final Clock clock;
  private final StateService stateService;
  private final BoardStop boardStop;
  private final JobFaultBook faults;
  private volatile boolean ready;

  public JobScheduler(
      Catalog catalog,
      TaskScheduler scheduler,
      Clock clock,
      StateService stateService,
      BoardStop boardStop) {
    this.faults = catalog.faults();
    this.scheduler = scheduler;
    this.clock = clock;
    this.stateService = stateService;
    this.boardStop = boardStop;
    catalog.all().forEach(this::register);
  }

  private void register(BackgroundJob job) {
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
  // a job is a plug-in: whatever its interval read throws, the last interval stands
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private @Nullable Duration every(BackgroundJob job) {
    try {
      return job.every();
    } catch (RuntimeException _) {
      return Objects.requireNonNull(runs.get(job.id())).lastEvery();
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
      run.due();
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

  private void schedule(BackgroundJob job) {
    JobRun run = Objects.requireNonNull(runs.get(job.id()));
    run.scheduled(scheduler.schedule(() -> execute(job, run), context -> next(job, run, context)));
  }

  // a job is a plug-in: whatever its interval read throws is reported and retried
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private @Nullable Instant next(BackgroundJob job, JobRun run, TriggerContext context) {
    Instant started = context.lastActualExecution();
    if (started == null) {
      return clock.instant();
    }
    try {
      return run.next(job.every(), started);
    } catch (RuntimeException e) {
      run.failures().fail(job.id(), e, clock.millis());
      return started.plus(RETRY);
    }
  }

  // the schedule's boundary: no failure of a job may end the schedule
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private void execute(BackgroundJob job, JobRun run) {
    if (boardStop.stopped()) {
      return;
    }
    if (!run.begin(clock.millis())) {
      return;
    }
    try {
      JobFaultBook.Booking booking = new JobFaultBook.Booking();
      run.failures().booked(booking);
      faults.during(booking, () -> runOnce(job));
      run.failures().recovered(job.id());
    } catch (WindowsUnreadable unreadable) {
      log.atDebug()
          .setMessage("job skipped")
          .addKeyValue("job", job.id())
          .addKeyValue("cause", Causes.of(unreadable))
          .addKeyValue("effect", "the next run asks again")
          .log();
    } catch (AssistantUnavailable open) {
      log.atDebug()
          .setMessage("job skipped")
          .addKeyValue("job", job.id())
          .addKeyValue("cause", open.lastCause())
          .addKeyValue("effect", "the next run asks again")
          .log();
    } catch (Processes.Stopped _) {
      log.atInfo()
          .setMessage("job stopped with jagt")
          .addKeyValue("job", job.id())
          .addKeyValue("effect", "nothing written, the next start asks again")
          .log();
    } catch (Throwable t) {
      // any failure is logged, never allowed to end the schedule
      run.failures().fail(job.id(), t, clock.millis());
    } finally {
      run.finish();
    }
  }

  private void runOnce(BackgroundJob job) {
    if (job instanceof TaskJob taskJob) {
      taskJob.runOn(stateService.tasks());
    } else {
      job.run();
    }
  }

  public record Status(
      String id,
      String describe,
      @Nullable Duration every,
      @Nullable Long lastStartedAt,
      @Nullable String lastError,
      @Nullable Long nextRunAt,
      boolean running,
      String serves) {}

  /**
   * {@code nextRunAt} is the soonest run of any job, or null when nothing is scheduled; {@code
   * failing} says each job whose last run threw or booked a handled failure, with its cause.
   */
  public record Summary(int count, @Nullable Long nextRunAt, List<String> failing) {}

  /** The declared jobs and those each {@link JobSource} holds. */
  @Component
  public static class Catalog {

    private final List<BackgroundJob> all;
    private final JobFaultBook faults;

    public Catalog(List<BackgroundJob> declared, List<JobSource> sources, JobFaultBook faults) {
      this.faults = faults;
      all = new ArrayList<>(declared);
      sources.forEach(source -> all.addAll(source.jobs()));
    }

    JobFaultBook faults() {
      return faults;
    }

    List<BackgroundJob> all() {
      return List.copyOf(all);
    }
  }
}
