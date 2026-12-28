package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.RegionIds.CHECKS;
import static dev.jagt.orchestrator.flow.RegionIds.DEPLOY;
import static dev.jagt.orchestrator.flow.RegionIds.INFRA;
import static dev.jagt.orchestrator.flow.RegionIds.LIFECYCLE;
import static dev.jagt.orchestrator.flow.RegionIds.REPORT;
import static dev.jagt.orchestrator.flow.RegionIds.REQUEST;
import static dev.jagt.orchestrator.flow.RegionIds.STOP;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.deploy.ChecksPhase;
import dev.jagt.orchestrator.flow.deploy.DeployPhase;
import dev.jagt.orchestrator.flow.deploy.InfraPhase;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.repo.RequestPhase;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.flow.session.StopHold;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Turn.Holder;
import dev.jagt.statechart.Configuration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * The one decider of progress: per tick, what each task's steps in flight call for, a beat silent
 * past its step's budget spending its row of {@link StepPolicy}.
 */
public record Reconciler(TaskChart taskChart, Arbiter.Profile profile, Budgets budgets) {

  Decision decide(Stored task, long now) {
    if (task.pendingStop() != null) {
      return new Decision.Stop(new ProgressStep.JudgeRound(), task.pendingStop());
    }
    Optional<TaskMove.Ticked> ticked = ticked(task);
    if (ticked.isPresent()) {
      ProgressStep step =
          ticked.get().redOnDeploy() ? new ProgressStep.Deploy() : new ProgressStep.HostRead();
      return new Decision.Land(step, ticked.get());
    }
    List<ProgressStep> steps = inFlight(task);
    Optional<Decision> claim =
        steps.stream()
            .filter(ProgressStep.JudgeRound.class::isInstance)
            .map(step -> missed(step, task.beats().get(step), now))
            .flatMap(Optional::stream)
            .findFirst();
    if (claim.isPresent()) {
      return claim.get();
    }
    Optional<Decision> red =
        steps.stream().filter(step -> redRead(step, task)).findFirst().map(Reconciler::red);
    if (red.isPresent()) {
      return red.get();
    }
    return steps.stream()
        .map(step -> missed(step, task.beats().get(step), now))
        .flatMap(Optional::stream)
        .findFirst()
        .orElseGet(Decision.Stay::new);
  }

  /** A stopped task keeps only the step whose read can end its stop. */
  List<ProgressStep> inFlight(Stored task) {
    Configuration chart = task.chart();
    StopKind stop = chart.get(STOP);
    List<ProgressStep> running = running(task);
    if (stop == StopKind.NONE) {
      return running;
    }
    return running.stream().filter(step -> endsOn(step) == stop).toList();
  }

  Holder holder(Stored task) {
    Configuration chart = task.chart();
    return Turns.next(
        chart.get(LIFECYCLE),
        chart.get(REPORT),
        chart.get(STOP) == StopKind.NONE ? StopHold.NONE : StopHold.HUMAN,
        checkers(chart),
        profile.at(chart.get(MasterRegion.REGION), task.lead()),
        facts(task));
  }

  private static Facts facts(Stored task) {
    Configuration chart = task.chart();
    boolean checksGreen =
        chart.get(CHECKS) != ChecksPhase.UNREAD
            && (task.checks() == Pipeline.GREEN || task.checks() == Pipeline.NONE);
    return Facts.defaults()
        .withDelivery(
            Facts.Delivery.defaults()
                .withHasReviewRequest(chart.get(REQUEST) != RequestPhase.NONE)
                .withChecksGreen(checksGreen));
  }

  private List<ProgressStep> running(Stored task) {
    Configuration chart = task.chart();
    TaskStatus status = chart.get(LIFECYCLE);
    Holder holder = holder(task);
    return ProgressStep.ALL.stream()
        .filter(step -> runs(step, holder, status, chart, task))
        .toList();
  }

  private boolean runs(
      ProgressStep step, Holder holder, TaskStatus status, Configuration chart, Stored task) {
    return switch (step) {
      case null -> throw new IllegalArgumentException("step");
      case ProgressStep.SessionTurn turn ->
          holder == Holder.Fixed.SESSION && !StageStatuses.awaitingVerification(status);
      case ProgressStep.Verifying verification -> status == TaskStatus.VERIFYING;
      case ProgressStep.HostRead read ->
          chart.get(REQUEST) == RequestPhase.OPEN
              && (HandOverStatuses.waitsOnTheHost(status) || StatusSets.READ.contains(status));
      case ProgressStep.InfraRerun rerun -> chart.get(INFRA) == InfraPhase.ARMED;
      case ProgressStep.JudgeRound round -> task.beats().containsKey(step);
      case ProgressStep.Deploy deploy ->
          (deploying(chart) || partlyPressed(status, task)) && task.deploy() != Pipeline.GREEN;
    };
  }

  private static boolean partlyPressed(TaskStatus status, Stored task) {
    return StatusSets.WAITING_DEPLOY.contains(status)
        && task.beats().containsKey(new ProgressStep.Deploy());
  }

  private static boolean deploying(Configuration chart) {
    DeployPhase phase = chart.get(DEPLOY);
    return chart.get(LIFECYCLE) == TaskStatus.DEPLOYED
        && (phase == DeployPhase.LANDING || phase == DeployPhase.CHECK_ASKED);
  }

  private static StopKind endsOn(ProgressStep step) {
    return switch (step) {
      case null -> throw new IllegalArgumentException("step");
      case ProgressStep.HostRead read -> StopKind.HOST_READ;
      case ProgressStep.Deploy deploy -> StopKind.DEPLOY_READ;
      case ProgressStep.SessionTurn _,
          ProgressStep.Verifying _,
          ProgressStep.InfraRerun _,
          ProgressStep.JudgeRound _ ->
          StopKind.NONE;
    };
  }

  /**
   * The tick, where the stored facts land the task elsewhere; a deploy in flight red past its
   * re-runs is recorded as held by its red pipeline.
   */
  private Optional<TaskMove.Ticked> ticked(Stored task) {
    Configuration chart = task.chart();
    boolean read = chart.get(CHECKS) == ChecksPhase.READ;
    ProgressStep deploy = new ProgressStep.Deploy();
    TaskMove.Ticked tick =
        new TaskMove.Ticked(
            facts(task).delivery().checksGreen(),
            read && task.checks() == Pipeline.RED,
            task.resolved(),
            inFlight(task).contains(deploy)
                && task.deploy() == Pipeline.RED
                && spent(deploy, task.beats().get(deploy)),
            false,
            false);
    Configuration landed =
        taskChart
            .chart()
            .step(chart, ChartFacts.ticked(false, Map.of(), tick), tick)
            .configuration();
    return landed.get(LIFECYCLE) == chart.get(LIFECYCLE) ? Optional.empty() : Optional.of(tick);
  }

  private static Decision red(ProgressStep step) {
    return switch (step) {
      case null -> throw new IllegalArgumentException("step");
      case ProgressStep.Verifying verification -> new Decision.Repeat(step);
      case ProgressStep.SessionTurn _,
          ProgressStep.HostRead _,
          ProgressStep.InfraRerun _,
          ProgressStep.JudgeRound _,
          ProgressStep.Deploy _ ->
          new Decision.Rerun(step);
    };
  }

  private boolean redRead(ProgressStep step, Stored task) {
    Beat beat = task.beats().get(step);
    return switch (step) {
      case null -> throw new IllegalArgumentException("step");
      case ProgressStep.Deploy deploy -> task.deploy() == Pipeline.RED && !spent(step, beat);
      case ProgressStep.Verifying verification -> beat != null && beat.reds() > 0;
      case ProgressStep.SessionTurn _,
          ProgressStep.HostRead _,
          ProgressStep.InfraRerun _,
          ProgressStep.JudgeRound _ ->
          false;
    };
  }

  private boolean spent(ProgressStep step, @Nullable Beat beat) {
    return beat != null && beat.reds() >= StepPolicy.of(step, budgets).redReads();
  }

  private Optional<Decision> missed(ProgressStep step, @Nullable Beat last, long now) {
    StepPolicy policy = StepPolicy.of(step, budgets);
    boolean held =
        budgets.reachLost()
            && (step instanceof ProgressStep.InfraRerun || step instanceof ProgressStep.Deploy);
    if (held || last == null || now - last.lastAt() < policy.deadline().toMillis()) {
      return Optional.empty();
    }
    if (last.attempts() < policy.retries()) {
      return Optional.of(new Decision.Retry(step));
    }
    if (last.attempts() < policy.retries() + policy.restarts()) {
      return Optional.of(new Decision.Restart(step));
    }
    return policy.ending(now);
  }

  private Map<String, CheckerPhase> checkers(Configuration chart) {
    Map<String, String> plain = chart.toPlain();
    return taskChart.composition().checkers().stream()
        .collect(
            Collectors.toMap(
                Function.identity(),
                id -> CheckerPhase.valueOf(Objects.requireNonNull(plain.get(id)))));
  }
}
