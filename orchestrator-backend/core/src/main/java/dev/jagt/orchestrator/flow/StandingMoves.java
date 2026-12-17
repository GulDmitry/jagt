package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.StopTriage;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/** The moves of a task's stop, and the tick that lands the status its stored facts call for. */
public final class StandingMoves {

  private final Reduction engine;

  StandingMoves(Reduction engine) {
    this.engine = engine;
  }

  /** {@code task} stopped by {@code stop}; where a stop already stands, it stands alone. */
  public TaskState stop(TaskState task, TaskStop stop, long now) {
    return engine.step(task, new TaskMove.StopSet(stop), now);
  }

  /** {@code task} with {@code read} on its stop, where that stop is the one keyed {@code key}. */
  public TaskState triaged(TaskState task, String key, StopTriage read) {
    TaskStop stop = task.work().stop();
    return stop != null && stop.triage() == null && stop.key().equals(key)
        ? task.withWork(w -> w.withStop(stop.withTriage(read)))
        : task;
  }

  /** {@code task} whose verification run starts at {@code now}: its deadline counts afresh. */
  public TaskState verificationStarted(TaskState task, long now) {
    return VerificationBeat.started(task, now);
  }

  /** {@code task} whose verification failed again on the tree it already failed on. */
  public TaskState verificationRepeated(TaskState task) {
    return VerificationBeat.repeated(task);
  }

  /** {@code task} whose verification reads start afresh, a lift having ended the stop they set. */
  public TaskState verificationLifted(TaskState task) {
    return VerificationBeat.cleared(task);
  }

  /** {@code task} with its stop lifted and its session due on the next model tier. */
  public TaskState escalated(TaskState task, long now) {
    return engine.step(task, new TaskMove.Escalated(), now);
  }

  /** {@code task} with its stop lifted by a human. */
  public TaskState lift(TaskState task, long now) {
    return engine.step(task, new TaskMove.Lifted(), now);
  }

  /**
   * {@code task} with the stop that ends on {@code ends} cleared, where it was counted on {@code
   * request} or none.
   */
  public TaskState ended(TaskState task, TaskStop.Trigger.Ends ends, String request, long now) {
    TaskStop standing = task.work().stop();
    return standing == null || !standing.countedOnOrNone(request)
        ? task
        : engine.step(task, new TaskMove.StopEnded(ends), now);
  }

  /**
   * {@code task} just linked to its requests, with a stop counted on a request it no longer carries
   * cleared.
   */
  public TaskState relinked(TaskState task, long now) {
    TaskStop standing = task.work().stop();
    return standing == null || !standing.voidedBy(task.placement().requests())
        ? task
        : engine.step(task, new TaskMove.RequestReplaced(), now);
  }

  /**
   * {@code task} where its stored facts land it, a turn the session's silence ended closed first;
   * the same instance where they land nothing, its turn left open. A landing on a request-derived
   * status is asked of {@code unshipped} first: work its worktree holds beyond the pushed head
   * keeps the status the session reported.
   */
  TaskState ticked(
      TaskState task,
      long startGraceMs,
      BooleanSupplier unshipped,
      Function<TaskStatus, @Nullable String> lineOf,
      long now) {
    boolean pushed = task.checks().headTip() != null;
    boolean greenOnHead = Facts.checksGreen(task) && pushed;
    boolean redOnHead =
        pushed && !task.checks().unread() && Pipeline.of(task.checks().read()) == Pipeline.RED;
    Turn turn = task.work().turnOrNone();
    TaskState settled =
        turn.open() && SessionPhase.endedTurn(task.work().session(), turn, startGraceMs, now)
            ? engine.step(task, new TaskMove.TurnClosed(), now)
            : task;
    boolean redOnDeploy = task.work().deploymentOrNone().heldByRedPipeline();
    TaskMove.Ticked tick =
        new TaskMove.Ticked(
            greenOnHead,
            redOnHead,
            task.checks().resolved(),
            redOnDeploy,
            false,
            Facts.deployLive(task));
    List<TaskEffect> effects = engine.effectsOf(settled, tick);
    if (TickLandings.landsOnTheRequest(effects, task) && unshipped.getAsBoolean()) {
      effects = engine.effectsOf(settled, TickLandings.withUnshipped(tick));
    }
    return effects.isEmpty()
        ? task
        : Reduction.applied(
            settled, effects, lineOf.apply(TickLandings.landedOn(effects, task)), false, now);
  }

  /** What the steps {@code task} has in flight call for, over its stored facts alone. */
  Decision decided(TaskState task, Arbiter.Profile profile, Budgets budgets, long now) {
    return new Reconciler(engine.chart(), profile, budgets)
        .decide(Stored.of(engine.chart(), task), now);
  }

  /**
   * {@code task} with the attempt a retry or a restart spends written on its step's beat, so a
   * restart of jagt does not spend it again; any other decision leaves it as it is.
   */
  TaskState attempted(TaskState task, Decision decision, long now) {
    Optional<ProgressStep> spending =
        switch (decision) {
          case Decision.Retry retry -> Optional.of(retry.step());
          case Decision.Restart restart -> Optional.of(restart.step());
          case null, default -> Optional.empty();
        };
    return spending
        .flatMap(step ->
            Optional.ofNullable(task.standing().beats().get(step.id()))
                .map(beat -> task.withStanding(s -> s.withBeat(step.id(), beat.attempted(now)))))
        .orElse(task);
  }
}
