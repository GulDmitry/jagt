package dev.jagt.orchestrator.job.idlesession;

import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.flow.session.Liveness;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.service.AgentSessions;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.git.WorktreeRemoval;
import dev.jagt.orchestrator.service.presence.SessionLedger;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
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

  /** The session's worktree first, then every other repository's of the task. */
  private static List<Path> worktrees(TaskState task) {
    return Stream.concat(
            Stream.of(task.placement().worktreePath()),
            task.repos().stream().map(TaskRepo::worktreePath))
        .filter(Objects::nonNull)
        .map(Path::of)
        .distinct()
        .toList();
  }

  private void end(String taskId, TaskState task) {
    ledger.sign(
        taskId,
        Generation.of(Generation.Kind.SESSION_START, task),
        new SessionSign.Ended(Liveness.IDLE_ENDED));
    worktrees(task).forEach(removal::reap);
    sessions.killWindows(taskId);
    log.atInfo()
        .setMessage("idle session ended")
        .addKeyValue("task", taskId)
        .addKeyValue("status", task.standing().status())
        .addKeyValue("cause", Liveness.IDLE_ENDED)
        .log();
  }
}
