package dev.jagt.orchestrator.job.reconcile;

import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.service.SessionActivity;
import dev.jagt.orchestrator.service.SessionNudges;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.StepStanding;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.review.Untaken;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.Step;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * A session silent past its turn's deadline: one nudge to a running one, then the standing
 * instruction on a fresh session; the stop names a review round the session never took.
 */
@Service
@RequiredArgsConstructor
public class SessionTurnEffect implements StepEffect {

  static final String NUDGE = "your turn ended with no report.";
  static final String RELAY = "a fresh session took over: your turn ended with no report.";

  private final StepRelay relay;
  private final StepStanding stepStanding;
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
    boolean running = task(taskId).filter(task -> SessionPhase.wakeableSince(task) > 0).isPresent();
    if (!running || activity.composing(taskId) || sessions.resubmitUnsentNudge(taskId)) {
      return;
    }
    relay.say(taskId, Step.SILENT, NUDGE, stepStanding.standing(taskId));
  }

  @Override
  public void restart(String taskId) {
    String facts =
        untaken(taskId).map(round -> RELAY + " Take round " + round.tag() + ".").orElse(RELAY);
    relay.relay(
        taskId, Step.SILENT, facts, StepRelay.Delivery.UNDER_FRESH, stepStanding.standing(taskId));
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
