package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.plan.PlanGate;
import java.util.List;
import java.util.Optional;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

class TaskReducerHoldsProperties {

  private static final TaskChart CHART = new TaskChart(Composition.builtIn());
  private static final TaskReducer REDUCER =
      new TaskReducer(CHART, _ -> {}, _ -> {}, _ -> {}, _ -> {});

  @Property
  void deployConflictNeverTravelsWithStatusChange(
      @ForAll("tasks") TaskState start, @ForAll("moves") List<TaskMove> moves) {
    assertThat(
            moves.stream()
                .reduce(
                    start,
                    TaskReducerHoldsProperties::stepAssertingConflictStaysWithStatus,
                    (_, right) -> right))
        .isNotNull();
  }

  private static TaskState stepAssertingConflictStaysWithStatus(TaskState task, TaskMove move) {
    TaskState next = REDUCER.reduce(task, move, "step", true, 1_000);
    Optional.of(next)
        .filter(moved -> moved.standing().status() != task.standing().status())
        .filter(_ ->
            task.standing().status() == TaskStatus.DEPLOY_CONFLICT
                || Optional.ofNullable(task.work().deployment())
                    .flatMap(Deployment::conflictedTarget)
                    .isEmpty())
        .ifPresent(moved ->
            assertThat(
                    Optional.ofNullable(moved.work().deployment())
                        .flatMap(Deployment::conflictedTarget))
                .isEmpty());
    return next;
  }

  @Property
  void stopEndsOnlyOnLiftOrOnItsOwnEnd(
      @ForAll("tasks") TaskState start, @ForAll("moves") List<TaskMove> moves) {
    assertThat(
            moves.stream()
                .reduce(
                    start,
                    (task, move) -> {
                      TaskState next = REDUCER.reduce(task, move, "step", true, 1_000);
                      Optional.ofNullable(task.work().stop())
                          .filter(stop ->
                              !(move instanceof TaskMove.Lifted)
                                  && !(move instanceof TaskMove.StopEnded ended
                                      && stop.trigger().endsOn(ended.ends())))
                          .ifPresent(stop -> assertThat(next.work().stop()).isEqualTo(stop));
                      return next;
                    },
                    (_, right) -> right))
        .isNotNull();
  }

  @Property
  void requiredPlanGateOpensOnlyOnTheApproval(
      @ForAll("tasks") TaskState start, @ForAll("moves") List<TaskMove> moves) {
    assertThat(
            moves.stream()
                .reduce(
                    start,
                    (task, move) -> {
                      TaskState next = REDUCER.reduce(task, move, "step", true, 1_000);
                      Optional.of(task)
                          .filter(before -> before.gate().planGate() == PlanGate.REQUIRED)
                          .filter(_ -> !(move instanceof TaskMove.PlanApproved))
                          .ifPresent(
                              _ -> assertThat(next.gate().planGate()).isEqualTo(PlanGate.REQUIRED));
                      return next;
                    },
                    (_, right) -> right))
        .isNotNull();
  }

  @Property
  void questionStandsUntilTheSessionSpeaksOrVerdictIsRead(
      @ForAll("tasks") TaskState start, @ForAll("moves") List<TaskMove> moves) {
    assertThat(
            moves.stream()
                .reduce(
                    start,
                    TaskReducerHoldsProperties::stepAssertingQuestionStands,
                    (_, right) -> right))
        .isNotNull();
  }

  private static TaskState stepAssertingQuestionStands(TaskState task, TaskMove move) {
    TaskState next = REDUCER.reduce(task, move, "step", true, 1_000);
    Optional.of(task)
        .filter(before -> before.standing().report().asks())
        .filter(_ ->
            !(move instanceof TaskMove.Said
                || move instanceof TaskMove.Stamped
                || move instanceof TaskMove.Verified))
        .ifPresent(
            before -> assertThat(next.standing().report()).isEqualTo(before.standing().report()));
    return next;
  }

  @Property
  void gitChangeLeavesOnlyOnTrustMove(
      @ForAll("tasks") TaskState start, @ForAll("moves") List<TaskMove> moves) {
    assertThat(
            moves.stream()
                .reduce(
                    start,
                    (task, move) -> {
                      TaskState next = REDUCER.reduce(task, move, "step", true, 1_000);
                      Optional.of(task)
                          .filter(taskState -> taskState.gate().gitStateChanged())
                          .filter(_ -> !(move instanceof TaskMove.GitTrusted))
                          .ifPresent(_ -> assertThat(next.gate().gitStateChanged()).isTrue());
                      return next;
                    },
                    (_, right) -> right))
        .isNotNull();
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
