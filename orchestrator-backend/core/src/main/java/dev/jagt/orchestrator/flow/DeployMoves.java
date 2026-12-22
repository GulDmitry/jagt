package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.flow.deploy.InfraPhase;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.turn.AgentReport;

/**
 * The moves of a task's deploy: its checkers' reads, passes and rounds, its steps and its
 * infrastructure re-runs.
 */
public final class DeployMoves {

  private final Reduction engine;

  DeployMoves(Reduction engine) {
    this.engine = engine;
  }

  /**
   * {@code task} whose session answered {@code means} on {@code reported}: a round of {@code role}
   * it declines holds DEPLOYED.
   */
  TaskState checkerDeclined(
      TaskState task, String role, AgentReport means, TaskStatus reported, long now) {
    return engine.step(task, new TaskMove.Checked.RoundDeclined(role, means, reported), now);
  }

  /**
   * {@code task} whose {@code role} read of {@code step} on {@code digest} ended: the turn it
   * opened closes where it still stands.
   */
  public TaskState checkerReadEnded(
      TaskState task, String role, String step, String digest, long now) {
    return engine.step(
        task,
        new TaskMove.Checked.ReadEnded(role, task.work().turnOrNone().holds(step, digest)),
        now);
  }

  /** {@code task} that {@code role} passed at the deploy standing on {@code sha}. */
  public TaskState checkerPassed(TaskState task, String role, String sha) {
    return engine.step(
        task, Resolving.resolved(task, new TaskMove.Checked.Passed(role, sha, false)));
  }

  /**
   * {@code task} that {@code role} sent a round on, the deploy's asked {@code digest} and the
   * {@code rows} it carried.
   */
  public TaskState checkerRoundSent(TaskState task, String role, String digest, String rows) {
    return engine.step(
        task, Resolving.resolved(task, new TaskMove.Checked.RoundSent(role, digest, rows, false)));
  }

  /**
   * {@code task} with {@code retry} armed in place of any still waiting, the ones sent since the
   * last lift kept.
   */
  public TaskState infraArmed(TaskState task, InfraRetry retry) {
    return InfraRerunBeat.armed(engine.step(task, new HostMove.InfraArmed(retry)));
  }

  /** {@code task} without the armed re-run, and without the sent ones where {@code all}. */
  public TaskState infraCleared(TaskState task, boolean all) {
    return InfraRerunBeat.ended(
        engine.step(
            task, Resolving.resolved(task, new HostMove.InfraCleared(all, InfraPhase.NONE))));
  }

  /** {@code task} whose armed re-run went out at {@code now}, counted with those sent. */
  public TaskState infraSent(TaskState task, InfraRetry retry, long now) {
    return InfraRerunBeat.ended(engine.step(task, new HostMove.InfraSent(retry), now));
  }

  /**
   * {@code task} with {@code step} recorded on its deployment; a step the phase has no edge for is
   * dropped.
   */
  public TaskState deployStepped(TaskState task, DeployStep step, long now) {
    return DeployBeat.stepped(
        task, engine.step(task, new TaskMove.DeployStepped(step), now), step, now);
  }

  /**
   * {@code task} whose stalled conflict is put to the Master, once, as its session's question
   * {@code reason}; where no conflict stands, nothing is asked.
   */
  public TaskState conflictReferred(TaskState task, String reason, long now) {
    boolean unasked =
        task.work()
            .currentConflict(task.standing())
            .filter(conflict -> !conflict.askedTheArbiter())
            .isPresent();
    TaskState referred = deployStepped(task, new DeployStep.Referred(), now);
    boolean nowAsked =
        referred
            .work()
            .currentConflict(referred.standing())
            .filter(Conflict::askedTheArbiter)
            .isPresent();
    return unasked && nowAsked
        ? Reduction.stayed(
            engine.step(referred, new TaskMove.Said(AgentReport.QUESTION)), reason, false, now)
        : referred;
  }
}
