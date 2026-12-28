package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.Standing;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class StucksHeldTest {

  private static final long NOW = 3_600_000L;

  private final TaskChart chart = new TaskChart(Composition.builtIn());
  private final Budgets budgets = Budgets.uniform(Duration.ofMinutes(10));
  private final Stucks stucks =
      new Stucks(new Reconciler(chart, Arbiter.Profile.OFF, budgets), budgets);

  @Test
  void aTaskTheHumanHoldsIsNotStuckWhateverHowLongItWaits() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
            .standing(sb -> sb.lastActiveAt(1_000L))
            .build();

    assertThat(stucks.read(Stored.of(chart, task), task, NOW)).isEmpty();
  }

  @ParameterizedTest
  @CsvSource({"3000000, true", "3000001, false"})
  void aStepIsStuckOnceItHasStoodItsWholeDeadline(long since, boolean stuck) {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.lastActiveAt(since))
            .build();

    assertThat(stucks.read(Stored.of(chart, task), task, NOW).isPresent()).isEqualTo(stuck);
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  void anArmedRerunPastItsDeadlineIsStuckOnlyWhileJagtsOwnReachIsNotLost(boolean reachLost) {
    Budgets reach = budgets.withReachLost(reachLost);
    Stucks reaching = new Stucks(new Reconciler(chart, Arbiter.Profile.OFF, reach), reach);
    TaskState armed =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .standing(sb -> sb.lastActiveAt(1_000L))
            .build()
            .withChecks(c ->
                c.withInfraRetries(
                    List.of(
                        InfraRetry.armed(
                            1_000,
                            "shop",
                            "https://host.invalid/p/1",
                            "unit-tests",
                            "api_failure",
                            1,
                            2))));

    assertThat(reaching.read(Stored.of(chart, armed), armed, NOW).isPresent())
        .isEqualTo(!reachLost);
  }

  @Test
  void aSessionTurnPastItsDeadlineIsStuckEvenWhileJagtsOwnReachIsLost() {
    Budgets reach = budgets.withReachLost(true);
    Stucks reaching = new Stucks(new Reconciler(chart, Arbiter.Profile.OFF, reach), reach);
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.lastActiveAt(1_000L))
            .build();

    assertThat(reaching.read(Stored.of(chart, task), task, NOW))
        .contains(new Stuck(Stuck.Reason.NO_SESSION, "SESSION_TURN"));
  }

  @Test
  void aClosedTaskIsNotStuck() {
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DONE)
            .standing(sb -> sb.lastActiveAt(1_000L))
            .build();

    assertThat(stucks.read(Stored.of(chart, task), task, NOW)).isEmpty();
  }

  @Test
  void aDeployedTaskWithNoDeployInFlightRestsUntilTheDoneVerbAndIsNotStuck() {
    TaskState deployed =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED)
            .standing(sb -> sb.lastActiveAt(1_000L))
            .build();

    assertThat(stucks.read(Stored.of(chart, deployed), deployed, NOW)).isEmpty();
  }

  @Test
  void aTaskOwedItsStopIsNotStuck() {
    TaskState owed =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb ->
                sb.lastActiveAt(1_000L)
                    .pending(
                        new Standing.Pending(
                            null, List.of(new TaskStop(TaskStop.Trigger.MISS, 5L, "a miss")))))
            .build();

    assertThat(stucks.read(Stored.of(chart, owed), owed, NOW)).isEmpty();
  }
}
