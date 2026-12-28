package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Standing;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.function.UnaryOperator;

/** The moves of a task's turn and session: what is said, relayed, signed and observed. */
public final class TurnMoves {

  private final Reduction engine;

  TurnMoves(Reduction engine) {
    this.engine = engine;
  }

  /**
   * {@code task} with the report a session made; a status that holds its line keeps a report that
   * is not a question.
   */
  TaskState said(TaskState task, AgentReport means) {
    return JudgeRoundBeat.cleared(engine.step(task, new TaskMove.Said(means)));
  }

  /** {@code task} with the report a verb's stamp means. */
  TaskState stamped(TaskState task, AgentReport means) {
    return engine.step(task, new TaskMove.Stamped(means));
  }

  /**
   * {@code task} whose session was handed the turn {@code step} opens; a turn already open is
   * replaced.
   */
  public TaskState relayed(TaskState task, String step, String digest, String answered, long now) {
    return JudgeRoundBeat.cleared(
        engine.step(task, new TaskMove.Relayed(step, digest, answered), now));
  }

  /** {@code task} whose turn a report closed, the next holder's starting at {@code now}. */
  public TaskState turnClosed(TaskState task, long now) {
    return JudgeRoundBeat.cleared(engine.step(task, new TaskMove.TurnClosed(), now));
  }

  /**
   * {@code task} with the status and stored parts {@code saved} holds, written back as one move.
   */
  public TaskState claimRestored(TaskState task, Standing.PendingClaim.Saved saved, long now) {
    return saved.restorePartsTo(task.withStatus(saved.status(), saved.message(), now));
  }

  /** {@code task} with the turn {@code before} put back where a relay failed to send. */
  public TaskState turnRestored(TaskState task, Turn before) {
    return engine.step(task, new TaskMove.TurnRestored(before));
  }

  /**
   * {@code task} with the sign its session made recorded; a sign the phase has no edge for is
   * dropped. For a sign made on the state the caller already holds, with no earlier read to go
   * stale.
   */
  public TaskState signed(TaskState task, SessionSign sign, long now) {
    return signed(task, Generation.of(Generation.Kind.SESSION_START, task), sign, now);
  }

  /** As {@link #signed}, for a sign read off the session that started {@code readAt}. */
  public TaskState signed(TaskState task, Generation readAt, SessionSign sign, long now) {
    return engine.step(task, new TaskMove.Signed(readAt, sign), now);
  }

  /**
   * {@code reads} applied to {@code task} as it stands, or {@code task} unchanged, the drop logged,
   * where it has moved past {@code readAt}: what a read took before a move never lands after it.
   */
  public TaskState observed(TaskState task, Generation readAt, UnaryOperator<TaskState> reads) {
    return engine.movedPast(task, readAt) ? task : reads.apply(task);
  }

  /** {@code task} whose session starts over: nothing the old one signed speaks for the new one. */
  public TaskState sessionStartedOver(TaskState task) {
    return engine.step(task, new TaskMove.SessionStartedOver());
  }
}
