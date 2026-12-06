package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.ChecksUnread;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.repo.GitTrust;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

class TaskReducerTurnAndDoorsProperties {

  private static final TaskChart CHART = new TaskChart(Composition.builtIn());
  private static final TaskReducer REDUCER = new TaskReducer(CHART, _ -> {}, _ -> {});

  @Property
  void turnCountsExactlyOneMoreOnEveryRelayAndCloseAndOtherwiseNotAtAll(
      @ForAll("tasks") TaskState start, @ForAll("moves") List<TaskMove> moves) {
    assertThat(
            moves.stream()
                .reduce(
                    start,
                    TaskReducerTurnAndDoorsProperties::stepAssertingTurnCount,
                    (_, right) -> right))
        .isNotNull();
  }

  private static TaskState stepAssertingTurnCount(TaskState task, TaskMove move) {
    TaskState next = REDUCER.reduce(task, move, "step", true, 1_000);
    long id = task.work().turnOrNone().id();
    Optional.of(move)
        .filter(TaskReducerTurnAndDoorsProperties::countsTurn)
        .ifPresent(_ -> assertThat(next.work().turnOrNone().id()).isEqualTo(id + 1));
    Optional.of(move)
        .filter(m -> m instanceof TaskMove.TurnRestored _)
        .ifPresent(m ->
            assertThat(next.work().turnOrNone()).isEqualTo(((TaskMove.TurnRestored) m).before()));
    Optional.of(move)
        .filter(m -> !(countsTurn(m) || m instanceof TaskMove.TurnRestored))
        .ifPresent(_ -> assertThat(next.work().turnOrNone().id()).isEqualTo(id));
    return next;
  }

  private static boolean countsTurn(TaskMove move) {
    return move instanceof TaskMove.Relayed
        || move instanceof TaskMove.TurnClosed
        || (move instanceof TaskMove.Checked.ReadEnded ended && ended.holds());
  }

  @Property
  void noMoveSentWithoutTimeYieldsAnEffectThatReadsOne(
      @ForAll("tasks") TaskState task,
      @ForAll("timelessDoors") Function<TaskState, TaskState> door) {
    assertThatCode(() -> door.apply(task)).doesNotThrowAnyException();
  }

  @Provide
  Arbitrary<Function<TaskState, TaskState>> timelessDoors() {
    TaskRepo extra = TaskRepo.of("registry", "/wt-registry");
    return Arbitraries.of(AgentReport.class).flatMap(report -> doorsFor(report, extra));
  }

  private static Arbitrary<Function<TaskState, TaskState>> doorsFor(
      AgentReport report, TaskRepo extra) {
    return Arbitraries.of(
        task -> REDUCER.planAsked(task, true),
        task -> REDUCER.planAsked(task, false),
        REDUCER::planApproved,
        REDUCER::noPlanDeclared,
        REDUCER::autoplanned,
        task -> REDUCER.said(task, report),
        task -> REDUCER.stamped(task, report),
        task -> REDUCER.arbiterLeft(task, "deploy x"),
        REDUCER::arbiterTook,
        task -> REDUCER.arbiterUnanswered(task, "d1"),
        task -> REDUCER.arbiterAskedStop(task, "key"),
        task -> REDUCER.arbiterLiftedStops(task, 2),
        task -> REDUCER.arbiterSealed(task, "s", 4),
        REDUCER::arbiterVerdictGone,
        task -> REDUCER.checkerPassed(task, "acceptance", "api@abc"),
        task -> REDUCER.checkerRoundSent(task, "acceptance", "d1", "- row"),
        task -> REDUCER.turnRestored(task, new Turn("ship", 2, "d", 500, Map.of(), List.of())),
        REDUCER::sessionStartedOver,
        task -> REDUCER.gitTrusted(task, GitTrust.of(Map.of("b", "2"))),
        task -> REDUCER.gitChanged(task, "b changed"),
        task -> REDUCER.gitRepoJoined(task, GitTrust.of(Map.of("c", "3"))),
        task -> REDUCER.repoAsked(task, "registry"),
        task -> REDUCER.repoAsked(task, null),
        task -> REDUCER.repoAttached(task, extra),
        task -> REDUCER.placed(task, List.of(extra), "origin/main"),
        task -> REDUCER.mergedByGit(task, "api", true),
        task -> REDUCER.mergedByGit(task, "api", false),
        task -> REDUCER.mergedByHost(task, "api"),
        task -> REDUCER.headSeen(task, "t1"),
        task -> REDUCER.checksRead(task, "failed", "t1"),
        task -> REDUCER.checksUnread(task, new ChecksUnread(500, "no listing")),
        task -> REDUCER.approvalRead(task, true),
        task ->
            REDUCER.infraArmed(
                task,
                InfraRetry.armed(
                    9_000, "shop", "https://host.invalid/p/1", "unit-tests", "x", 1, 3)),
        task -> REDUCER.infraCleared(task, true),
        task -> REDUCER.infraCleared(task, false));
  }

  @Provide
  Arbitrary<TaskState> tasks() {
    return TaskReducerArbitraries.tasks();
  }

  @Provide
  Arbitrary<List<TaskMove>> moves() {
    return TaskReducerArbitraries.moves();
  }
}
