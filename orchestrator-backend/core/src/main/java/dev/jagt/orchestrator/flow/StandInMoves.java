package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.role.MasterPhase;
import dev.jagt.orchestrator.task.TaskState;

/** What the stand-in left, took and sealed on a task. */
public final class StandInMoves {

  private final Reduction engine;

  StandInMoves(Reduction engine) {
    this.engine = engine;
  }

  /** {@code task} whose Master offered the human {@code step} instead of pressing it. */
  public TaskState arbiterLeft(TaskState task, String step) {
    return noted(task, new MasterNote.Left(step));
  }

  /** {@code task} whose Master no longer leaves a step to the human. */
  public TaskState arbiterTook(TaskState task) {
    return noted(task, new MasterNote.Took());
  }

  /** {@code task} whose Master gave the question {@code digest} no usable answer. */
  public TaskState arbiterUnanswered(TaskState task, String digest) {
    return noted(task, new MasterNote.Unanswered(digest));
  }

  /** {@code task} whose Master pressed deploy on the arrival {@code arrival}. */
  public TaskState arbiterPressedDeploy(TaskState task, String arrival) {
    return noted(task, new MasterNote.PressedDeploy(arrival));
  }

  /** {@code task} whose Master was asked about the stop {@code key}. */
  public TaskState arbiterAskedStop(TaskState task, String key) {
    return noted(task, new MasterNote.AskedStop(key));
  }

  /**
   * {@code task} whose Master has lifted {@code count} stops since the human's last lift or deploy.
   */
  public TaskState arbiterLiftedStops(TaskState task, int count) {
    return noted(task, new MasterNote.LiftedStops(count));
  }

  /** {@code task} whose human handed the Master {@code right} alone, or took it back. */
  public TaskState arbiterHanded(TaskState task, String right, boolean handed) {
    return noted(task, new MasterNote.Handed(right, handed));
  }

  /**
   * {@code task} with the fingerprint of the verdict jagt wrote for its Master, answering {@code
   * round}.
   */
  public TaskState arbiterSealed(TaskState task, String seal, long round) {
    return noted(task, new MasterNote.Sealed(seal, round));
  }

  /** {@code task} whose Master found the verdict file it sealed gone or not the one jagt wrote. */
  public TaskState arbiterVerdictGone(TaskState task) {
    return arbiterSealed(task, "", 0);
  }

  private TaskState noted(TaskState task, MasterNote note) {
    return engine.step(
        task, Resolving.resolved(task, new TaskMove.MasterNoted(note, MasterPhase.STANDS_IN)));
  }
}
