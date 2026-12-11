package dev.jagt.orchestrator.job.session;

import dev.jagt.orchestrator.flow.capability.Watch;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.flow.session.TurnKind;
import dev.jagt.orchestrator.job.TaskJob;
import dev.jagt.orchestrator.port.AgentPresence;
import dev.jagt.orchestrator.port.JobFaults;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.SessionActivity;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.Step;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Once per start, a running session holding an open turn and writing while jagt was down repeats
 * its last report, which may be lost.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RestartAskJob implements TaskJob {

  static final String FACTS = "jagt was restarted.";

  private final SessionActivity activity;
  private final AgentPresence presence;
  private final StepRelay relay;
  private final AliveStamp alive;
  private final JobFaults faults;

  @Override
  public String id() {
    return "restart-ask";
  }

  @Override
  public String describe() {
    return "ask each warm running session holding an open turn and writing while jagt was down to"
        + " repeat its last report, once after a start";
  }

  @Override
  public @Nullable Duration every() {
    return null;
  }

  @Override
  public Serves serves() {
    return Serves.TASKS;
  }

  @Override
  public Watch watch() {
    return Watch.defaults().withTurns(TurnKind.OPEN);
  }

  @Override
  public void run(String taskId, TaskState task) {
    ask(taskId, SessionStanding.of(task));
  }

  private boolean running(String taskId) {
    try {
      return presence.agentLive(taskId);
    } catch (AgentPresence.Unread _) {
      return false;
    }
  }

  // one task's failed read must not stop the others': any failure is the job's fault
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private void ask(String taskId, SessionStanding read) {
    if (!running(taskId) || activity.composing(taskId)) {
      log.atInfo()
          .setMessage("restart ask skipped")
          .addKeyValue("task", taskId)
          .addKeyValue(
              "cause",
              "no session is running, its window was not read, or the human is typing in it")
          .addKeyValue("effect", "nothing said, the session is not revived for it")
          .log();
      return;
    }
    if (activity.cold(taskId)) {
      log.atInfo()
          .setMessage("restart ask skipped")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", "the session is idle past its cache lifetime")
          .addKeyValue("effect", "nothing said, its report predates anything the restart lost")
          .log();
      return;
    }
    long down = alive.lastAliveBefore();
    if (down == 0 || !activity.loggedSince(taskId, down)) {
      log.atInfo()
          .setMessage("restart ask skipped")
          .addKeyValue("task", taskId)
          .addKeyValue(
              "cause", "its log was not written while jagt was down, or jagt left no alive stamp")
          .addKeyValue("effect", "nothing said, no report of it was lost")
          .log();
      return;
    }
    try {
      relay.say(taskId, Step.RESTARTED, FACTS, read);
    } catch (RuntimeException e) {
      faults.faulted(Causes.of(e));
      log.atWarn()
          .setMessage("restart ask not sent")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "the session was not asked")
          .log();
    }
  }
}
