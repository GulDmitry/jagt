package dev.jagt.orchestrator.job.idlesession;

import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.service.AgentSessions;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.git.WorktreeRemoval;
import dev.jagt.orchestrator.service.presence.SessionLedger;
import dev.jagt.orchestrator.task.TaskState;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** Ends a task's session for good: its process tree and the window around it. */
@Service
@RequiredArgsConstructor
@Slf4j
public class SessionEndings {

  private final IdleSessions idle;
  private final SessionLedger ledger;
  private final WorktreeRemoval removal;
  private final AgentSessions sessions;

  /** Reaps before the window closes: a closed CLI orphans the servers it started. */
  public void endIfIdle(String taskId, TaskState task) {
    try {
      if (idle.endable(taskId, task)) {
        end(taskId, task);
      }
    } catch (IllegalStateException unread) {
      log.atWarn()
          .setMessage("idle session not ended")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", Causes.of(unread))
          .addKeyValue("effect", "looked at again next tick")
          .log();
    }
  }

  private void end(String taskId, TaskState task) {
    ledger.sign(
        taskId,
        Generation.of(Generation.Kind.SESSION_START, task),
        new SessionSign.Ended(SessionPhase.IDLE_ENDED));
    removal.reap(Path.of(task.placement().worktreePath()));
    sessions.killWindows(taskId);
    log.atInfo()
        .setMessage("idle session ended")
        .addKeyValue("task", taskId)
        .addKeyValue("status", task.standing().status())
        .addKeyValue("cause", SessionPhase.IDLE_ENDED)
        .log();
  }
}
