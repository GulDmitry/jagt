package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.turn.StepBeat;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;

class StucksTest {

  private static final long NOW = 3_600_000L;

  private final TaskChart chart = new TaskChart(Composition.builtIn());
  private final Budgets budgets = Budgets.uniform(Duration.ofMinutes(10));
  private final Stucks stucks =
      new Stucks(new Reconciler(chart, Arbiter.Profile.OFF, budgets), budgets);

  @Test
  void aWorkingTaskPastItsTurnBudgetWithNoBeatAndNoSessionIsStuckWithNoSession() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.lastActiveAt(1_000L))
            .build();

    assertThat(stucks.read(Stored.of(chart, task), task, NOW))
        .contains(new Stuck(Stuck.Reason.NO_SESSION, "SESSION_TURN"));
  }

  @Test
  void aWorkingTaskWithinItsTurnBudgetIsNotStuck() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.lastActiveAt(NOW - 1_000L))
            .build();

    assertThat(stucks.read(Stored.of(chart, task), task, NOW)).isEmpty();
  }

  @Test
  void aWorkingTaskWhoseTurnBeatStandsIsItsRowsToAct() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb ->
                sb.lastActiveAt(1_000L)
                    .beats(Map.of("SESSION_TURN", new StepBeat(1_000L, 1_000L, 0, 0, ""))))
            .build();

    assertThat(stucks.read(Stored.of(chart, task), task, NOW)).isEmpty();
  }

  @Test
  void aWorkingTaskWhoseSessionRunsIsNotStuck() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.lastActiveAt(1_000L))
            .work(w ->
                w.session(
                    Session.defaults()
                        .withWindow(new Session.Window(Session.Window.State.RUNNING, 0, 0))))
            .build();

    assertThat(stucks.read(Stored.of(chart, task), task, NOW)).isEmpty();
  }

  @Test
  void aTaskTheHostHoldsWithNoStepInFlightIsStuckWithNoCeiling() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .standing(sb -> sb.lastActiveAt(1_000L))
            .build();

    assertThat(stucks.read(Stored.of(chart, task), task, NOW))
        .contains(new Stuck(Stuck.Reason.NO_CEILING, "NONE"));
  }
}
