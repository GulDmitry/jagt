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
  private final Presence presence;

  public Facts.Reach facts() {
    return Facts.Reach.defaults()
        .withScenarios(scenarios.ready())
        .withShellEscape(shellEscape.ready())
        .withHost(presence.host());
  }

  public Facts.Reach facts(TaskState task) {
    return facts().withWaitsOn(waits.waitingOn(task));
  }

  /** Which host pieces the machine has, so a verb needing one it lacks is not offered. */
  @FunctionalInterface
  public interface Presence {

    Facts.Host host();
  }

  /** What a task's ship, sweep or deploy waits on, in one line; null where it waits on nothing. */
  @FunctionalInterface
  public interface Waits {

    @Nullable String waitingOn(TaskState task);
  }
}
