package dev.jagt.orchestrator.job.session;

import dev.jagt.orchestrator.flow.capability.Watch;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.job.TaskJob;
import dev.jagt.orchestrator.port.AgentPresence;
import dev.jagt.orchestrator.port.JobFaults;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.stop.StopEndings;
import dev.jagt.orchestrator.task.TaskState;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Looks for the window of every task stopped for want of one, so the stop can end once it runs
 * again.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class SessionAliveJob implements TaskJob {

  private final AgentPresence agents;
  private final StopEndings endings;
  private final JobFaults faults;

  @Override
  public String id() {
    return "session-alive";
  }

  @Override
  public String describe() {
    return "look for the window of a task stopped because a step never landed, and end the stop"
        + " once it runs";
  }

  @Override
  public Duration every() {
    return Duration.ofMinutes(1);
  }

  @Override
  public Serves serves() {
    return Serves.TASKS;
  }

  @Override
  public Watch watch() {
    return Watch.defaults().withStops(StopKind.SESSION_ALIVE);
  }

  @Override
  public void run(String taskId, TaskState task) {
    look(taskId);
  }

  // one task's failed read must not stop the others': any failure is the job's fault
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private void look(String taskId) {
    try {
      if (agents.agentLive(taskId)) {
        endings
            .endOnSessionAlive(taskId)
            .ifPresent(stop ->
                log.atInfo()
                    .setMessage("stop voided by read")
                    .addKeyValue("task", taskId)
                    .addKeyValue("trigger", stop.trigger())
                    .addKeyValue("read", "session alive")
                    .log());
      }
    } catch (AgentPresence.Unread unread) {
      log.atDebug()
          .setMessage("session window unread")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", Causes.of(unread))
          .addKeyValue("effect", "the stop stands")
          .log();
    } catch (RuntimeException e) {
      faults.faulted(Causes.of(e));
      log.atWarn()
          .setMessage("session read failed")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", Causes.of(e))
          .addKeyValue("effect", "look again in a minute")
          .log();
    }
  }
}
