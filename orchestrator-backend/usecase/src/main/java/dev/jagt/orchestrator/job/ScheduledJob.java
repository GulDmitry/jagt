package dev.jagt.orchestrator.job;

import dev.jagt.orchestrator.task.TaskState;
import java.time.Duration;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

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

  default Serves serves() {
    return Serves.HOUSEKEEPING;
  }

  /** A run never overlaps itself, but every job shares one pool; {@code tasks} is the state's. */
  void runOn(Map<String, TaskState> tasks);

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
