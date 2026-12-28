package dev.jagt.orchestrator.job.session;

import dev.jagt.orchestrator.flow.capability.Watch;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.flow.session.TurnKind;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.TaskJob;
import dev.jagt.orchestrator.port.AgentPresence;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.SessionActivity;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Reading;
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
  public JobOutcome run(String taskId, TaskState task) {
    return ask(taskId, SessionStanding.of(task));
  }

  private boolean running(String taskId) {
    return presence.agentLive(taskId) instanceof Reading.Read<Boolean>(Boolean live) && live;
  }

  private JobOutcome ask(String taskId, SessionStanding read) {
    if (!running(taskId) || activity.composing(taskId)) {
      log.atInfo()
          .setMessage("restart ask skipped")
          .addKeyValue("task", taskId)
          .addKeyValue(
              "cause",
              "no session is running, its window was not read, or the human is typing in it")
          .addKeyValue("effect", "nothing said, the session is not revived for it")
          .log();
      return JobOutcome.ran();
    }
    if (activity.cold(taskId)) {
      log.atInfo()
          .setMessage("restart ask skipped")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", "the session is idle past its cache lifetime")
          .addKeyValue("effect", "nothing said, its report predates anything the restart lost")
          .log();
      return JobOutcome.ran();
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
      return JobOutcome.ran();
    }
    try {
      relay.say(taskId, Step.RESTARTED, FACTS, read);
      return JobOutcome.ran();
    } catch (PortFailure e) {
      return JobOutcome.faulted(Causes.of(e));
    }
  }
}
