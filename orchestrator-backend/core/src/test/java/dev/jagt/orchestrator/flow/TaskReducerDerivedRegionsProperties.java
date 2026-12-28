package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.deploy.ApprovalPhase;
import dev.jagt.orchestrator.flow.deploy.ChecksPhase;
import dev.jagt.orchestrator.flow.deploy.InfraPhase;
import dev.jagt.orchestrator.flow.repo.GitPhase;
import dev.jagt.orchestrator.flow.repo.RepoPhase;
import dev.jagt.orchestrator.flow.repo.RequestPhase;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.flow.role.MasterPhase;
import dev.jagt.orchestrator.flow.session.StopHold;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

class TaskReducerDerivedRegionsProperties {

  private static final TaskChart CHART = new TaskChart(Composition.builtIn());
  private static final TaskReducer REDUCER =
      new TaskReducer(CHART, _ -> {}, _ -> {}, _ -> {}, _ -> {});

  @Property
  void eachDerivedRegionReadFromTheNewRecordIsTheStateTheTakenEdgeDeclared(
      @ForAll("tasks") TaskState start, @ForAll("moves") List<TaskMove> moves) {
    assertThat(
            moves.stream()
                .reduce(
                    start,
                    TaskReducerDerivedRegionsProperties::stepAssertingRegionsMatchChart,
                    (_, right) -> right))
        .isNotNull();
  }

  private static TaskState stepAssertingRegionsMatchChart(TaskState task, TaskMove raw) {
    TaskMove move = Resolving.resolved(task, raw);
    Map<String, String> declared = CHART.step(Phases.of(task), move).configuration().toPlain();
    TaskState next = REDUCER.reduce(task, move, "step", true, 1_000);
    assertThat(
            Map.of(
                "git",
                GitPhase.of(next.gate().gitTrust()).name(),
                "repo",
                RepoPhase.of(next.work().repoRequest()).name(),
                "request",
                RequestPhase.of(next).name(),
                "checks",
                ChecksPhase.of(next).name(),
                "approval",
                ApprovalPhase.of(next).name(),
                "infra",
                InfraPhase.of(next).name(),
                "acceptance",
                CheckerPhase.of(next, Checkers.ACCEPTANCE).name()))
        .isEqualTo(
            Map.of(
                "git",
                declared.get("git"),
                "repo",
                declared.get("repo"),
                "request",
                declared.get("request"),
                "checks",
                declared.get("checks"),
                "approval",
                declared.get("approval"),
                "infra",
                declared.get("infra"),
                "acceptance",
                declared.get("acceptance")));
    return next;
  }

  @Property
  void acceptanceHoldsTheTurnOnlyWhileItsReadRuns(
      @ForAll("tasks") TaskState start, @ForAll("moves") List<TaskMove> moves) {
    assertThat(
            moves.stream()
                .reduce(
                    start,
                    TaskReducerDerivedRegionsProperties::stepAssertingAcceptanceHoldsTurn,
                    (_, right) -> right))
        .isNotNull();
  }

  private static TaskState stepAssertingAcceptanceHoldsTurn(TaskState task, TaskMove raw) {
    TaskState next = REDUCER.reduce(task, Resolving.resolved(task, raw), "step", true, 1_000);
    Optional.of(next)
        .filter(
            moved -> !StageStatuses.finished(moved.standing().status()) && !moved.work().stopped())
        .ifPresent(TaskReducerDerivedRegionsProperties::assertAcceptanceHoldsTurnOnlyWhileReading);
    return next;
  }

  private static void assertAcceptanceHoldsTurnOnlyWhileReading(TaskState moved) {
    assertThat(
            Turns.next(
                    moved.standing().status(),
                    moved.standing().report(),
                    StopHold.NONE,
                    new Checkers(new TaskChart(Composition.builtIn())).of(moved),
                    Arbiter.Profile.OFF,
                    Facts.defaults())
                .equals(new Turn.Holder.Role("acceptance")))
        .isEqualTo(CheckerPhase.of(moved, Checkers.ACCEPTANCE) == CheckerPhase.READING);
  }

  @Property
  void theMasterReadsTheRoundOnlyWhileItsVerdictStands(
      @ForAll("tasks") TaskState start, @ForAll("moves") List<TaskMove> moves) {
    assertThat(
            moves.stream()
                .reduce(
                    start,
                    TaskReducerDerivedRegionsProperties::stepAssertingMasterRead,
                    (_, right) -> right))
        .isNotNull();
  }

  private static TaskState stepAssertingMasterRead(TaskState task, TaskMove raw) {
    TaskMove move = Resolving.resolved(task, raw);
    TaskState next = REDUCER.reduce(task, move, "step", true, 1_000);
    Optional.of(next)
        .filter(moved ->
            MasterPhase.of(moved) != MasterPhase.LEFT
                && StandInStatuses.readByTheArbiter(moved.standing().status()))
        .ifPresent(moved -> {
          TaskState read =
              REDUCER.standIn().arbiterSealed(moved, "fingerprint", moved.work().turnOrNone().id());
          assertThat(MasterPhase.of(read)).isEqualTo(MasterPhase.READ);
          assertThat(MasterPhase.of(REDUCER.standIn().arbiterVerdictGone(read)))
              .isEqualTo(MasterPhase.STANDS_IN);
        });
    return next;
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
