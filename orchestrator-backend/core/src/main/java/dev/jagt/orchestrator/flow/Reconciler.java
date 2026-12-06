package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.ChartRegions.CHECKS;
import static dev.jagt.orchestrator.flow.ChartRegions.DEPLOY;
import static dev.jagt.orchestrator.flow.ChartRegions.INFRA;
import static dev.jagt.orchestrator.flow.ChartRegions.LIFECYCLE;
import static dev.jagt.orchestrator.flow.ChartRegions.REPORT;
import static dev.jagt.orchestrator.flow.ChartRegions.REQUEST;
import static dev.jagt.orchestrator.flow.ChartRegions.STOP;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.deploy.ChecksPhase;
import dev.jagt.orchestrator.flow.deploy.DeployPhase;
import dev.jagt.orchestrator.flow.deploy.InfraPhase;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.repo.RequestPhase;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.flow.role.MasterPhase;
import dev.jagt.orchestrator.flow.session.StopHold;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.StepBeat;
import dev.jagt.orchestrator.task.turn.Turn.Holder;
import dev.jagt.statechart.Configuration;
import java.time.Duration;
import java.util.HashMap;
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
    Optional<TaskMove.Ticked> ticked = ticked(task);
    if (ticked.isPresent()) {
      ProgressStep step =
          ticked.get().redOnDeploy() ? new ProgressStep.Deploy() : new ProgressStep.HostRead();
      return new Decision.Land(step, ticked.get());
    }
    List<ProgressStep> steps = inFlight(task);
    Optional<ProgressStep> red =
        steps.stream()
            .filter(step -> redRead(step, task) && !spent(step, task.beats().get(step)))
            .findFirst();
    if (red.isPresent()) {
      return new Decision.Rerun(red.get());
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
        profile.at(chart.get(MasterRegion.REGION)),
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
      case ProgressStep.SessionTurn turn -> Holder.Fixed.SESSION.equals(holder);
      case ProgressStep.Verifying verification -> status == TaskStatus.VERIFYING;
      case ProgressStep.HostRead read ->
          chart.get(REQUEST) == RequestPhase.OPEN
              && (StatusSets.waitsOnTheHost(status) || StatusSets.READ.contains(status));
      case ProgressStep.InfraRerun rerun -> chart.get(INFRA) == InfraPhase.ARMED;
      case ProgressStep.JudgeRound round ->
          Holder.Fixed.ARBITER.equals(holder)
              && chart.get(MasterRegion.REGION) == MasterPhase.STANDS_IN;
      case ProgressStep.Deploy deploy -> deploying(chart) && task.deploy() != Pipeline.GREEN;
    };
  }

  private static boolean deploying(Configuration chart) {
    DeployPhase phase = chart.get(DEPLOY);
    return chart.get(LIFECYCLE) == TaskStatus.DEPLOYED
        && (phase == DeployPhase.LANDING || phase == DeployPhase.CHECK_ASKED);
  }

  private static StopKind endsOn(ProgressStep step) {
    return switch (step) {
      case ProgressStep.HostRead read -> StopKind.HOST_READ;
      case ProgressStep.Deploy deploy -> StopKind.DEPLOY_READ;
      case null, default -> StopKind.NONE;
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
                && redRead(deploy, task)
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

  private static boolean redRead(ProgressStep step, Stored task) {
    return step instanceof ProgressStep.Deploy && task.deploy() == Pipeline.RED;
  }

  private boolean spent(ProgressStep step, @Nullable Beat beat) {
    return beat != null && beat.reds() >= StepPolicy.of(step, budgets).redReads();
  }

  private Optional<Decision> missed(ProgressStep step, @Nullable Beat last, long now) {
    StepPolicy policy = StepPolicy.of(step, budgets);
    if (last == null || now - last.lastAt() < policy.deadline().toMillis()) {
      return Optional.empty();
    }
    if (last.attempts() < policy.retries()) {
      return Optional.of(new Decision.Retry(step));
    }
    if (last.attempts() < policy.retries() + policy.restarts()) {
      return Optional.of(new Decision.Restart(step));
    }
    return policy.stop(now).map(stop -> new Decision.Stop(step, stop));
  }

  private Map<String, CheckerPhase> checkers(Configuration chart) {
    Map<String, String> plain = chart.toPlain();
    return taskChart.composition().checkers().stream()
        .collect(
            Collectors.toMap(
                Function.identity(),
                id -> CheckerPhase.valueOf(Objects.requireNonNull(plain.get(id)))));
  }

  /**
   * How long each step's beat may stay silent before it counts as missed; while {@code reachLost}
   * says jagt's own reach of a third party is lost, the host read's clock is held.
   */
  public record Budgets(
      Duration sessionTurn,
      Duration verification,
      Duration hostRead,
      Duration infraRerun,
      Duration judgeRound,
      Duration deploy,
      boolean reachLost) {

    public static Budgets uniform(Duration deadline) {
      return new Budgets(deadline, deadline, deadline, deadline, deadline, deadline, false);
    }

    public Budgets withHostRead(Duration deadline) {
      return new Budgets(
          sessionTurn, verification, deadline, infraRerun, judgeRound, deploy, reachLost);
    }

    public Budgets withReachLost(boolean lost) {
      return new Budgets(sessionTurn, verification, hostRead, infraRerun, judgeRound, deploy, lost);
    }

    Duration deadline(ProgressStep step) {
      return switch (step) {
        case null -> throw new IllegalArgumentException("step");
        case ProgressStep.SessionTurn turn -> sessionTurn;
        case ProgressStep.Verifying verifying -> verification;
        case ProgressStep.HostRead read -> hostRead;
        case ProgressStep.InfraRerun rerun -> infraRerun;
        case ProgressStep.JudgeRound round -> judgeRound;
        case ProgressStep.Deploy deploying -> deploy;
      };
    }
  }

  /**
   * The stored facts a decision reads: the chart, the last pipeline reads, the beats, and whether
   * the last listed read counted every thread resolved.
   */
  record Stored(
      Configuration chart,
      Pipeline checks,
      Pipeline deploy,
      Map<ProgressStep, Beat> beats,
      boolean resolved) {

    /** A beat stored under an id no step has is not read. */
    static Stored of(TaskChart chart, TaskState task) {
      Map<ProgressStep, Beat> beats = new HashMap<>();
      ProgressStep.ALL.forEach(step -> {
        StepBeat stored = task.standing().beats().get(step.id());
        if (stored != null) {
          beats.put(
              step,
              new Beat(step, stored.since(), stored.lastAt(), stored.attempts(), stored.reds()));
        }
      });
      return new Stored(
          chart.configuration(task),
          Pipeline.of(task.checks().read()),
          task.work().deploymentOrNone().heldByRedPipeline() ? Pipeline.RED : Pipeline.UNKNOWN,
          beats,
          task.checks().resolved());
    }
  }

  public sealed interface Decision {

    record Stay() implements Decision {}

    /** A move the stored facts already call for, taken through the chart like any other; a tick. */
    record Land(ProgressStep step, TaskMove move) implements Decision {}

    /** The first red read of a step: its failed jobs run again and the step stays open. */
    record Rerun(ProgressStep step) implements Decision {}

    record Retry(ProgressStep step) implements Decision {}

    record Restart(ProgressStep step) implements Decision {}

    record Stop(ProgressStep step, TaskStop stop) implements Decision {}
  }
}
