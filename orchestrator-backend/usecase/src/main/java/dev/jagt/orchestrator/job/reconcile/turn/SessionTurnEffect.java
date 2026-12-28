package dev.jagt.orchestrator.job.reconcile.turn;

import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.flow.session.Silence;
import dev.jagt.orchestrator.job.reconcile.StepEffect;
import dev.jagt.orchestrator.service.SessionActivity;
import dev.jagt.orchestrator.service.SessionNudges;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.review.Untaken;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * A session silent past its turn's deadline: one nudge to a running one, then its notes' next step,
 * or the standing instruction on a fresh session where they name none; the stop names a review
 * round the session never took.
 */
@Service
@RequiredArgsConstructor
public class SessionTurnEffect implements StepEffect {

  private final SilentTurnRelay silent;
  private final SessionActivity activity;
  private final SessionNudges sessions;
  private final StateService state;

  @Override
  public ProgressStep step() {
    return new ProgressStep.SessionTurn();
  }

  @Override
  public void rerun(String taskId) {}

  /** A nudge left unsent is sent; a human's draft and a session whose process is down get none. */
  @Override
  public void retry(String taskId) {
    boolean running = task(taskId).filter(task -> Silence.wakeableSince(task) > 0).isPresent();
    if (!running || activity.composing(taskId) || sessions.resubmitUnsentNudge(taskId)) {
      return;
    }
    silent.nudge(taskId);
  }

  @Override
  public void restart(String taskId) {
    silent.restart(taskId);
  }

  @Override
  public String evidence(String taskId, TaskStop stop) {
    return untaken(taskId)
        .map(round -> stop.evidence() + ": review round " + round.tag() + " untaken")
        .orElse(stop.evidence());
  }

  private Optional<Untaken> untaken(String taskId) {
    return task(taskId).map(task -> task.round().untaken());
  }

  private Optional<TaskState> task(String taskId) {
    return state.task(state.canonicalTaskId(taskId));
  }
}
