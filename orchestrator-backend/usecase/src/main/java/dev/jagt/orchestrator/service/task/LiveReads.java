package dev.jagt.orchestrator.service.task;

import dev.jagt.orchestrator.flow.session.Liveness;
import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.flow.view.TaskView;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.service.log.ReadBounds;
import dev.jagt.orchestrator.service.review.Rounds;
import dev.jagt.orchestrator.service.session.SessionRoles;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Reading;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** What a task's last round left, what its checkers found and what its session shows now. */
@Component
@RequiredArgsConstructor
public class LiveReads {

  static final int MAX_LINE = 500;

  private final Rounds rounds;
  private final SessionScreens screens;
  private final SessionRoles roles;
  private final RoleResults results;

  public RoundState round(TaskState task, ConfigFile config) {
    return rounds.of(task, config);
  }

  /** The epoch millis the task's session cache goes cold, in the cache of the CLI it runs in. */
  public long coldAt(TaskState task, Duration cacheLifetime) {
    return Liveness.coldAt(task.work().session(), roles.of(task).transcript(), cacheLifetime);
  }

  public List<TaskView.RoleResult> roleResults(String taskId, TaskState task) {
    return results.of(taskId, task);
  }

  /**
   * The last non-blank line of the task's screen; empty where no window holds the session or its
   * screen cannot be read.
   */
  public Optional<String> lastLine(String taskId) {
    if (!(screens.screen(taskId) instanceof Reading.Read<String>(String shown))) {
      return Optional.empty();
    }
    return shown
        .lines()
        .map(String::strip)
        .filter(line -> !line.isEmpty())
        .reduce((_, newest) -> newest)
        .map(line -> ReadBounds.oldest(line, MAX_LINE));
  }
}
