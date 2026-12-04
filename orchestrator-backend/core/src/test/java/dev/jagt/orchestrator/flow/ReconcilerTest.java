package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.jagt.orchestrator.flow.Reconciler.Decision;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.task.master.MasterMode;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.Turn;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ReconcilerTest {

  private final TaskChart chart = new TaskChart(Composition.builtIn());
  private final Reconciler reconciler =
      new Reconciler(
          chart,
          new Arbiter.Profile(MasterMode.ACT, Set.of("plan", "deploy")),
          Duration.ofMinutes(1));

  static Stream<Arguments> decisions() {
    ProgressStep turn = new ProgressStep.SessionTurn();
    ProgressStep read = new ProgressStep.HostRead();
    ProgressStep deploy = new ProgressStep.Deploy();
    ProgressStep round = new ProgressStep.JudgeRound();
    return Stream.of(
        arguments(
            "a closed task has nothing in flight",
            Map.of("lifecycle", "DONE"),
            Pipeline.UNKNOWN,
            Map.of(),
            60_000L,
            new Decision.Stay()),
        arguments(
            "a fresh session beat waits",
            Map.of("lifecycle", "IN_PROGRESS"),
            Pipeline.UNKNOWN,
            Map.of(turn, new Beat(turn, 0, 0, 0, 0)),
            59_999L,
            new Decision.Stay()),
        arguments(
            "a missed session beat nudges first",
            Map.of("lifecycle", "IN_PROGRESS"),
            Pipeline.UNKNOWN,
            Map.of(turn, new Beat(turn, 0, 0, 0, 0)),
            60_000L,
            new Decision.Retry(turn)),
        arguments(
            "a missed session beat past its nudge relays",
            Map.of("lifecycle", "IN_PROGRESS"),
            Pipeline.UNKNOWN,
            Map.of(turn, new Beat(turn, 0, 0, 1, 0)),
            60_000L,
            new Decision.Restart(turn)),
        arguments(
            "a missed session beat past its relay stops undelivered",
            Map.of("lifecycle", "IN_PROGRESS"),
            Pipeline.UNKNOWN,
            Map.of(turn, new Beat(turn, 0, 0, 2, 0)),
            60_000L,
            new Decision.Stop(
                turn,
                new TaskMove.StopSet(
                    new TaskStop(TaskStop.Trigger.UNDELIVERED, 60_000L, "a step never landed")))),
        arguments(
            "a session beat waits while a checker reads",
            Map.of("lifecycle", "IN_PROGRESS", "acceptance", "READING"),
            Pipeline.UNKNOWN,
            Map.of(turn, new Beat(turn, 0, 0, 0, 0)),
            60_000L,
            new Decision.Stay()),
        arguments(
            "red checks on a failed request land nothing new",
            Map.of("lifecycle", "CI_FAILED", "request", "OPEN", "checks", "READ"),
            Pipeline.RED,
            Map.of(read, new Beat(read, 0, 0, 0, 0)),
            0L,
            new Decision.Stay()),
        arguments(
            "a task stopped on a host read keeps no session beat",
            Map.of("lifecycle", "IN_PROGRESS", "stop", "HOST_READ"),
            Pipeline.UNKNOWN,
            Map.of(turn, new Beat(turn, 0, 0, 0, 0)),
            60_000L,
            new Decision.Stay()),
        arguments(
            "green checks on the head of a polled request land reviewed",
            Map.of("lifecycle", "CI_POLLING", "request", "OPEN", "checks", "READ"),
            Pipeline.GREEN,
            Map.of(read, new Beat(read, 0, 0, 0, 0)),
            0L,
            new Decision.Land(read, new TaskMove.Ticked(true, false, true, false, false, false))),
        arguments(
            "red checks on the head of a polled request land failed",
            Map.of("lifecycle", "CI_POLLING", "request", "OPEN", "checks", "READ"),
            Pipeline.RED,
            Map.of(read, new Beat(read, 0, 0, 0, 0)),
            0L,
            new Decision.Land(read, new TaskMove.Ticked(false, true, true, false, false, false))),
        arguments(
            "a polled request read on another head lands nothing",
            Map.of("lifecycle", "CI_POLLING", "request", "OPEN", "checks", "STALE"),
            Pipeline.GREEN,
            Map.of(read, new Beat(read, 0, 0, 0, 0)),
            0L,
            new Decision.Stay()),
        arguments(
            "the judge round the master holds waits on a missed beat",
            Map.of("lifecycle", "PLAN_PENDING"),
            Pipeline.UNKNOWN,
            Map.of(round, new Beat(round, 0, 0, 1, 0)),
            60_000L,
            new Decision.Stay()),
        arguments(
            "a second red deploy read lands the conflict",
            Map.of("lifecycle", "DEPLOYED", "deploy", "LANDING"),
            Pipeline.RED,
            Map.of(deploy, new Beat(deploy, 0, 0, 0, 1)),
            0L,
            new Decision.Land(deploy, new TaskMove.Ticked(false, false, true, true, false, false))),
        arguments(
            "a first red deploy read re-runs its failed jobs",
            Map.of("lifecycle", "DEPLOYED", "deploy", "LANDING"),
            Pipeline.RED,
            Map.of(deploy, new Beat(deploy, 0, 0, 0, 0)),
            0L,
            new Decision.Rerun(deploy)),
        arguments(
            "a green deploy read leaves nothing in flight",
            Map.of("lifecycle", "DEPLOYED", "deploy", "LANDING"),
            Pipeline.GREEN,
            Map.of(deploy, new Beat(deploy, 0, 0, 1, 0)),
            60_000L,
            new Decision.Stay()));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("decisions")
  void decidesWhatTheStoredFactsCallFor(
      String fact,
      Map<String, String> regions,
      Pipeline pipeline,
      Map<ProgressStep, Beat> beats,
      long now,
      Decision expected) {
    Map<String, String> plain = new HashMap<>(chart.chart().initial().toPlain());
    plain.putAll(regions);
    Reconciler.Stored task =
        new Reconciler.Stored(chart.chart().configuration(plain), pipeline, pipeline, beats, true);

    Decision decided = reconciler.decide(task, now);

    assertThat(decided).isEqualTo(expected);
  }

  @Test
  void theHostHoldsApprovedRequestWhileItsChecksRunWhereTheMasterDeploys() {
    Map<String, String> plain = new HashMap<>(chart.chart().initial().toPlain());
    plain.putAll(Map.of("lifecycle", "APPROVED", "request", "OPEN", "checks", "READ"));
    Reconciler.Stored task =
        new Reconciler.Stored(
            chart.chart().configuration(plain), Pipeline.RUNNING, Pipeline.UNKNOWN, Map.of(), true);

    assertThat(reconciler.holder(task)).isEqualTo(Turn.Holder.CI);
  }

  @Test
  void theHostHoldsApprovedRequestWhoseLastReadOfItsChecksFailedEvenWhereTheStoredReadIsGreen() {
    Map<String, String> plain = new HashMap<>(chart.chart().initial().toPlain());
    plain.putAll(Map.of("lifecycle", "APPROVED", "request", "OPEN", "checks", "UNREAD"));
    Reconciler.Stored task =
        new Reconciler.Stored(
            chart.chart().configuration(plain), Pipeline.GREEN, Pipeline.UNKNOWN, Map.of(), true);

    assertThat(reconciler.holder(task)).isEqualTo(Turn.Holder.CI);
  }

  static Stream<Arguments> budgets() {
    return Stream.of(
        arguments(new ProgressStep.SessionTurn(), 1, 1),
        arguments(new ProgressStep.Verifying(), 1, 0),
        arguments(new ProgressStep.HostRead(), 0, 0),
        arguments(new ProgressStep.InfraRerun(), 2, 0),
        arguments(new ProgressStep.JudgeRound(), 0, 0),
        arguments(new ProgressStep.Deploy(), 0, 0));
  }

  @ParameterizedTest
  @MethodSource("budgets")
  void missedBeatSpendsTheRetriesAndRestartsOfItsStepsRow(
      ProgressStep step, int retries, int restarts) {
    StepPolicy row = StepPolicy.of(step);

    assertThat(row)
        .extracting(StepPolicy::retries, StepPolicy::restarts)
        .containsExactly(retries, restarts);
  }

  static Stream<Arguments> stops() {
    return Stream.of(
        arguments(new ProgressStep.Verifying(), TaskStop.Trigger.UNCHANGED_FAILURE),
        arguments(new ProgressStep.HostRead(), TaskStop.Trigger.CHECKS),
        arguments(new ProgressStep.InfraRerun(), TaskStop.Trigger.INFRA),
        arguments(new ProgressStep.Deploy(), TaskStop.Trigger.DEPLOY_UNREAD));
  }

  @ParameterizedTest
  @MethodSource("stops")
  void anExhaustedStepStopsOnTheTriggerOfItsRow(ProgressStep step, TaskStop.Trigger trigger) {
    Optional<TaskMove> stop = StepPolicy.of(step).stop(5L);

    assertThat(stop).contains(new TaskMove.StopSet(new TaskStop(trigger, 5L, trigger.reason())));
  }
}
