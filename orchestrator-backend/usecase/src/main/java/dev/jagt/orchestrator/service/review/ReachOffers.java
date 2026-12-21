package dev.jagt.orchestrator.service.review;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.port.reach.ScenarioReach;
import dev.jagt.orchestrator.port.reach.ShellEscapeReach;
import dev.jagt.orchestrator.task.TaskState;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** What the configuration lets jagt offer on any card. */
@Component
@RequiredArgsConstructor
public class ReachOffers {

  private final ScenarioReach scenarios;
  private final ShellEscapeReach shellEscape;
  private final Waits waits;

  public Facts.Reach facts() {
    return Facts.Reach.defaults()
        .withScenarios(scenarios.ready())
        .withShellEscape(shellEscape.ready());
  }

  public Facts.Reach facts(TaskState task) {
    return facts().withWaitsOn(waits.waitingOn(task));
  }

  /** What a task's ship, sweep or deploy waits on, in one line; null where it waits on nothing. */
  @FunctionalInterface
  public interface Waits {

    @Nullable String waitingOn(TaskState task);
  }
}
