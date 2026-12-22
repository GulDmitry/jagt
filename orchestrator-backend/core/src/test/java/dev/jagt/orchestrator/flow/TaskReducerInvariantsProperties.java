package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.deploy.InfraPhase;
import dev.jagt.orchestrator.flow.repo.RequestPhase;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;
import java.util.Optional;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

class TaskReducerInvariantsProperties {

  private static final TaskChart CHART = new TaskChart(Composition.builtIn());
  private static final FlowRules RULES = new FlowRules(CHART);
  private static final TaskReducer REDUCER =
      new TaskReducer(CHART, _ -> {}, _ -> {}, _ -> {}, _ -> {});

  @Property
  void mergedRequestNeverLetsShipRun(
      @ForAll("tasks") TaskState start, @ForAll("moves") List<TaskMove> moves) {
    assertThat(
            moves.stream()
                .reduce(
                    start,
                    TaskReducerInvariantsProperties::stepAssertingMergedRequestBlocksShip,
                    (_, right) -> right))
        .isNotNull();
  }

  private static TaskState stepAssertingMergedRequestBlocksShip(TaskState task, TaskMove move) {
    TaskState next = REDUCER.reduce(task, move, "step", true, 1_000);
    Optional.of(next)
        .filter(moved -> RequestPhase.of(moved) == RequestPhase.MERGED)
        .ifPresent(moved ->
            assertThat(
                    RULES.allows(
                        moved.standing().status(), TaskAction.SHIP, Facts.projected(moved)))
                .isFalse());
    return next;
  }

  @Property
  void newHeadNeverLeavesAnInfraRetryArmed(
      @ForAll("tasks") TaskState start, @ForAll("moves") List<TaskMove> moves) {
    assertThat(
            moves.stream()
                .reduce(
                    start,
                    (task, move) -> {
                      TaskState next = REDUCER.reduce(task, move, "step", true, 1_000);
                      Optional.of(move)
                          .filter(seen -> seen instanceof HostMove.HeadSeen head && head.moved())
                          .ifPresent(
                              _ -> assertThat(InfraPhase.of(next)).isNotEqualTo(InfraPhase.ARMED));
                      return next;
                    },
                    (_, right) -> right))
        .isNotNull();
  }

  @Property
  void moveTheChartHasNoEdgeForLeavesStatusDeploymentAndStopAlone(
      @ForAll("tasks") TaskState start, @ForAll("moves") List<TaskMove> moves) {
    assertThat(
            moves.stream()
                .reduce(
                    start,
                    TaskReducerInvariantsProperties::stepAssertingEffectlessMoveChangesNothing,
                    (_, right) -> right))
        .isNotNull();
  }

  private static TaskState stepAssertingEffectlessMoveChangesNothing(
      TaskState task, TaskMove move) {
    TaskState next = REDUCER.reduce(task, move, "step", true, 1_000);
    Optional.of(CHART.effects(Phases.of(task), move))
        .filter(List::isEmpty)
        .ifPresent(_ -> {
          assertThat(next.standing().status()).isEqualTo(task.standing().status());
          assertThat(next.work().deployment()).isEqualTo(task.work().deployment());
          assertThat(next.work().stop()).isEqualTo(task.work().stop());
        });
    return next;
  }

  @Property
  void theSameMovesFromTheSameTaskGiveTheSameTask(
      @ForAll("tasks") TaskState start, @ForAll("moves") List<TaskMove> moves) {
    TaskState first =
        moves.stream()
            .reduce(
                start,
                (task, move) -> REDUCER.reduce(task, move, "step", true, 1_000),
                (_, right) -> right);
    TaskState second =
        moves.stream()
            .reduce(
                start,
                (task, move) -> REDUCER.reduce(task, move, "step", true, 1_000),
                (_, right) -> right);

    assertThat(second).isEqualTo(first);
  }

  @Property
  void doneTaskStaysDone(@ForAll("tasks") TaskState start, @ForAll("moves") List<TaskMove> moves) {
    assertThat(
            moves.stream()
                .reduce(
                    start,
                    (task, move) -> {
                      TaskState next = REDUCER.reduce(task, move, "step", true, 1_000);
                      Optional.of(task)
                          .filter(before -> before.standing().status() == TaskStatus.DONE)
                          .ifPresent(
                              _ -> assertThat(next.standing().status()).isEqualTo(TaskStatus.DONE));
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
