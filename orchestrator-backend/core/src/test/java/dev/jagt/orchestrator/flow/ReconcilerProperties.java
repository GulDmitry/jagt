package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.ChartRegions.STOP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.MasterMode;
import dev.jagt.orchestrator.task.master.MasterRight;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.jqwik.api.Example;

class ReconcilerProperties {

  private static final TaskChart CHART = new TaskChart(Composition.builtIn());

  private static final Arbiter.Profile ACTS =
      new Arbiter.Profile(MasterMode.ACT, Set.of(MasterRight.PLAN.id(), MasterRight.DEPLOY.id()));

  private static final Set<TaskStatus> P4 = EnumSet.of(TaskStatus.VERIFYING, TaskStatus.SHIPPING);

  @Example
  void everyStateOfTwoReposKeepsSafetyAndTheFaultTableAndReachesItsGoal() {
    ReconcilerModel model = new ReconcilerModel(CHART, ACTS);
    ReconcilerRunModel run = model.explore();

    assertSoftly(soft -> {
      soft.assertThat(run.violations()).isEmpty();
      soft.assertThat(model.stalls(run, P4)).isEmpty();
      soft.assertThat(run.offTable()).isEmpty();
      soft.assertThat(run.states()).isEqualTo(12_974);
      soft.assertThat(ReconcilerBoundsModel.bound()).isEqualTo(11);
    });
  }

  @Example
  void deployRedTwiceIsConflictAndNoReachedWorldStopsUnreadOnRedDeploy() {
    ReconcilerRunModel run = new ReconcilerModel(CHART, ACTS).explore();

    Set<ReconcilerWorldModel> reached = run.reached().keySet();
    Predicate<ReconcilerWorldModel> deployedAfterRed =
        world ->
            world.status() == TaskStatus.DEPLOYED
                && world.deploy() == Pipeline.RUNNING
                && world.deployReds() == 1;
    assertSoftly(soft -> {
      soft.assertThat(reached)
          .noneMatch(world ->
              world.chart().get(STOP) == StopKind.DEPLOY_READ && world.deploy() == Pipeline.RED);
      soft.assertThat(reached).anyMatch(deployedAfterRed);
      soft.assertThat(reached).anyMatch(world -> world.status() == TaskStatus.DEPLOY_CONFLICT);
    });
  }

  @Example
  void theFaultTableListsEveryFaultAtEveryStepOnce() {
    List<List<Object>> pairs =
        ReconcilerFaultTableModel.CELLS.stream()
            .map(cell -> List.<Object>of(cell.fault(), cell.step()))
            .toList();

    assertThat(pairs).doesNotHaveDuplicates().hasSize(72);
  }
}
