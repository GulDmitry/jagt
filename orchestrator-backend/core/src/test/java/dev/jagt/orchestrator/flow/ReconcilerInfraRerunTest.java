package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.turn.StepBeat;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ReconcilerInfraRerunTest {

  private final TaskChart chart = new TaskChart(Composition.builtIn());
  private final Budgets budgets =
      Budgets.uniform(Duration.ofMinutes(10)).withInfraRerun(Duration.ZERO);

  static Stream<Arguments> reaches() {
    return Stream.of(
        arguments(false, new Decision.Retry(new ProgressStep.InfraRerun())),
        arguments(true, new Decision.Stay()));
  }

  @ParameterizedTest
  @MethodSource("reaches")
  void armedRerunFallenDueIsRetriedUnlessJagtsOwnReachIsLost(boolean reachLost, Decision expected) {
    TaskState armed =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
            .standing(sb -> sb.beats(Map.of("INFRA_RERUN", new StepBeat(1_000, 1_000, 0, 0, "p1"))))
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
    Reconciliations reconciliations =
        new Reconciliations(
            new FakeReducingStore(chart, armed),
            Clock.fixed(Instant.ofEpochMilli(2_000), ZoneOffset.UTC));

    Decision decided =
        reconciliations
            .reconcile("ABC-42", budgets.withReachLost(reachLost), Arbiter.Profile.OFF, () -> false)
            .decision();

    assertThat(decided).isEqualTo(expected);
  }
}
