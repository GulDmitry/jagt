package dev.jagt.orchestrator.job.scheduler;

import dev.jagt.orchestrator.job.ScheduledJob;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.TriggerContext;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.scheduling.support.TaskUtils;
import org.springframework.stereotype.Component;

/** What the shared scheduler calls for one job: its guarded run and the instant of the next. */
@Component
@RequiredArgsConstructor
@Slf4j
public class JobRunner {

  private static final Duration RETRY = Duration.ofSeconds(1);

  private final Clock clock;
  private final JobExecution execution;
  private final ApplicationEventPublisher events;

  Runnable guarded(ScheduledJob job, JobRun run) {
    return TaskUtils.decorateTaskWithErrorHandler(
        () -> execute(job, run),
        failure -> run.failures().fail(job.id(), failure, clock.millis()),
        true);
  }

  @Nullable Instant next(ScheduledJob job, JobRun run, TriggerContext context) {
    Optional<CronExpression> cron = job.cron();
    if (cron.isPresent()) {
      return onCron(cron.get(), run);
    }
    Instant started = context.lastActualExecution();
    if (started == null) {
      return clock.instant();
    }
    AtomicReference<@Nullable Instant> next = new AtomicReference<>(started.plus(RETRY));
    TaskUtils.decorateTaskWithErrorHandler(
            () -> next.set(run.cadence().afterStart(job.every(), started)),
            failure -> run.failures().fail(job.id(), failure, clock.millis()),
            false)
        .run();
    return next.get();
  }

  /**
   * The tick after now, not after the last start: one that passed while a run still went is
   * skipped, never run twice.
   */
  private @Nullable Instant onCron(CronExpression cron, JobRun run) {
    if (run.cadence().takeForced()) {
      return clock.instant();
    }
    ZonedDateTime next = cron.next(clock.instant().atZone(ZoneOffset.UTC));
    return run.cadence().at(next == null ? null : next.toInstant());
  }

  private void execute(ScheduledJob job, JobRun run) {
    if (!execution.admitted()) {
      return;
    }
    if (!run.begin(clock.millis())) {
      log.atDebug()
          .setMessage("job tick skipped")
          .addKeyValue("job", job.id())
          .addKeyValue("cause", "the last run is still going")
          .addKeyValue("effect", "that run goes on, none is started beside it")
          .log();
      return;
    }
    events.publishEvent(new JobRunChanged(job.id()));
    try {
      execution.run(job, run);
    } finally {
      run.finish();
      events.publishEvent(new JobRunChanged(job.id()));
    }
  }
}
