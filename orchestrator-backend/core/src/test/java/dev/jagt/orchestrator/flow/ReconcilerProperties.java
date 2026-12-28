package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.RegionIds.STOP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.flow.role.RoundLead;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.MasterMode;
import dev.jagt.orchestrator.task.master.MasterRight;
import java.time.Duration;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.jqwik.api.Example;

class ReconcilerProperties {

  private static final TaskChart CHART = new TaskChart(Composition.builtIn());

  private static final Arbiter.Profile ACTS =
      new Arbiter.Profile(
          MasterMode.ACT,
          Set.of(MasterRight.PLAN.id(), MasterRight.REPLAN.id(), MasterRight.DEPLOY.id()));

  private static final Set<TaskStatus> P4 = EnumSet.of(TaskStatus.VERIFYING, TaskStatus.SHIPPING);

  private static final ReconcilerModel MODEL = new ReconcilerModel(CHART, ACTS);
  private static final ReconcilerRunModel RUN = MODEL.explore();

  @Example
  void everyStateOfTwoReposKeepsSafetyAndTheFaultTableAndReachesItsGoal() {
    assertSoftly(soft -> {
      soft.assertThat(RUN.violations()).isEmpty();
      soft.assertThat(MODEL.stalls(RUN, P4)).isEmpty();
      soft.assertThat(RUN.offTable()).isEmpty();
      soft.assertThat(RUN.states()).isEqualTo(12_090);
      soft.assertThat(ReconcilerBoundsModel.bound()).isEqualTo(13);
    });
  }

  @Example
  void deployRedTwiceIsConflictAndNoReachedWorldStopsUnreadOnRedDeploy() {
    Set<ReconcilerWorldModel> reached = RUN.reached().keySet();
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

  @Example
  void judgeRoundFliesOnlyWhileOneClaimIsOpenAndDeployOnlyWhileItsPipelineLands() {
    Map<String, String> master = new HashMap<>(CHART.chart().initial().toPlain());
    master.put("lifecycle", "PLAN_PENDING");
    Map<String, String> masterLeft = new HashMap<>(master);
    masterLeft.put(Arbiter.ID, "LEFT");
    Map<ProgressStep, Beat> claim =
        Map.of(new ProgressStep.JudgeRound(), new Beat(new ProgressStep.JudgeRound(), 0, 0, 0, 0));
    Map<String, String> landing = new HashMap<>(CHART.chart().initial().toPlain());
    landing.putAll(Map.of("lifecycle", "DEPLOYED", "deploy", "LANDING"));
    Map<String, String> handed = new HashMap<>(landing);
    handed.put("deploy", "HANDED");
    Reconciler reconciler = new Reconciler(CHART, ACTS, Budgets.uniform(Duration.ofMinutes(1)));

    List<ProgressStep> judging =
        reconciler.inFlight(
            new Stored(
                CHART.chart().configuration(master),
                Pipeline.UNKNOWN,
                Pipeline.UNKNOWN,
                claim,
                true,
                null,
                RoundLead.SHIP));
    List<ProgressStep> left =
        reconciler.inFlight(
            new Stored(
                CHART.chart().configuration(masterLeft),
                Pipeline.UNKNOWN,
                Pipeline.UNKNOWN,
                Map.of(),
                true,
                null,
                RoundLead.SHIP));
    List<ProgressStep> landingRunning =
        reconciler.inFlight(
            new Stored(
                CHART.chart().configuration(landing),
                Pipeline.UNKNOWN,
                Pipeline.RUNNING,
                Map.of(),
                true,
                null,
                RoundLead.SHIP));
    List<ProgressStep> landingGreen =
        reconciler.inFlight(
            new Stored(
                CHART.chart().configuration(landing),
                Pipeline.UNKNOWN,
                Pipeline.GREEN,
                Map.of(),
                true,
                null,
                RoundLead.SHIP));
    List<ProgressStep> handedRunning =
        reconciler.inFlight(
            new Stored(
                CHART.chart().configuration(handed),
                Pipeline.UNKNOWN,
                Pipeline.RUNNING,
                Map.of(),
                true,
                null,
                RoundLead.SHIP));

    assertThat(judging).containsExactly(new ProgressStep.JudgeRound());
    assertThat(left).isEmpty();
    assertThat(landingRunning).containsExactly(new ProgressStep.Deploy());
    assertThat(landingGreen).isEmpty();
    assertThat(handedRunning).isEmpty();
  }
}
