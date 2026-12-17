package dev.jagt.orchestrator.job.scheduler;

import dev.jagt.orchestrator.job.BackgroundJob;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.TriggerContext;
import org.springframework.scheduling.support.TaskUtils;
import org.springframework.stereotype.Component;

/** What the shared scheduler calls for one job: its guarded run and the instant of the next. */
@Component
@RequiredArgsConstructor
public class JobRunner {

  private static final Duration RETRY = Duration.ofSeconds(1);

  private final Clock clock;
  private final JobExecution execution;
  private final ApplicationEventPublisher events;

  Runnable guarded(BackgroundJob job, JobRun run) {
    return TaskUtils.decorateTaskWithErrorHandler(
        () -> execute(job, run),
        failure -> run.failures().fail(job.id(), failure, clock.millis()),
        true);
  }

  @Nullable Instant next(BackgroundJob job, JobRun run, TriggerContext context) {
    Instant started = context.lastActualExecution();
    if (started == null) {
      return clock.instant();
    }
    AtomicReference<@Nullable Instant> next = new AtomicReference<>(started.plus(RETRY));
    TaskUtils.decorateTaskWithErrorHandler(
            () -> next.set(run.next(job.every(), started)),
            failure -> run.failures().fail(job.id(), failure, clock.millis()),
            false)
        .run();
    return next.get();
  }

  private void execute(BackgroundJob job, JobRun run) {
    if (!execution.admitted() || !run.begin(clock.millis())) {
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
