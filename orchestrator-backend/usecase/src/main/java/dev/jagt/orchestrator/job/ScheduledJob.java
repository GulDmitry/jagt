package dev.jagt.orchestrator.job;

import dev.jagt.orchestrator.task.TaskState;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.scheduling.support.CronExpression;

/**
 * What every unattended job declares, so it can be listed and validated: a bare {@link
 * BackgroundJob} or a {@link TaskJob} that acts on tasks.
 */
public interface ScheduledJob {

  /** Short, stable, lowercase. */
  String id();

  /** One line. */
  String describe();

  /** {@code null} means once, as soon as the application is up. */
  @Nullable Duration every();

  /** A schedule read in UTC that stands in for {@link #every()}; only a human's own job has one. */
  default Optional<CronExpression> cron() {
    return Optional.empty();
  }

  default Serves serves() {
    return Serves.HOUSEKEEPING;
  }

  /** A run never overlaps itself, but every job shares one pool; {@code tasks} is the state's. */
  JobOutcome runOn(Map<String, TaskState> tasks);

  /** Whom a job works for. */
  @RequiredArgsConstructor
  enum Serves {
    TASKS("your tasks"),
    ARBITER("the arbiter"),
    TRACKER("the tracker"),
    HOUSEKEEPING("housekeeping");

    private final String label;

    public String label() {
      return label;
    }
  }
}
