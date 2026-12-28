package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.service.session.SessionRoles;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.plan.PartRun;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Starts a part's session over once the last call of its worktree passed the context limit and the
 * session stands idle. A transcript is per worktree, so one pass restarts at most one part of a
 * worktree.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PartRestarts {

  private static final long IDLE_MILLIS = Duration.ofSeconds(30).toMillis();

  private final ConfigService config;
  private final SessionRoles roles;
  private final PartFreshStarts budget;
  private final PartSessions sessions;
  private final Clock clock;

  public void restartPastLimit(String taskId, TaskState task) {
    int limit = config.load().agent().contextLimitOrDefault();
    if (limit <= 0) {
      return;
    }
    AgentTranscript transcript = roles.of(task).transcript();
    task.gate().parts().stream()
        .filter(part -> !part.ended() && part.asks() == null)
        .filter(part -> sessions.live(taskId, part))
        .filter(part -> pastLimitAndIdle(transcript, sessions.worktreeOf(task, part), limit))
        .map(part -> sessions.worktreeOf(task, part))
        .distinct()
        .forEach(worktree -> restartOneIn(taskId, task, worktree));
  }

  private boolean pastLimitAndIdle(AgentTranscript transcript, Path worktree, int limit) {
    return transcript.lastContextTokens(worktree) instanceof Reading.Read<Long>(Long tokens)
        && tokens > limit
        && transcript.lastSessionActivity(worktree) instanceof Reading.Read<Long>(Long lastActive)
        && clock.millis() - lastActive > IDLE_MILLIS;
  }

  private void restartOneIn(String taskId, TaskState task, Path worktree) {
    task.gate().parts().stream()
        .filter(part -> !part.ended() && part.asks() == null)
        .filter(part -> sessions.worktreeOf(task, part).equals(worktree))
        .filter(part -> sessions.live(taskId, part))
        .findFirst()
        .filter(part -> admitted(taskId, part))
        .ifPresent(part -> restart(taskId, part));
  }

  private boolean admitted(String taskId, PartRun part) {
    return budget.admit(taskId, part.id(), FreshReason.CONTEXT_LIMIT.cause())
        == FreshStartBudget.Verdict.OPEN;
  }

  private void restart(String taskId, PartRun part) {
    sessions.reopen(taskId, part.id());
    log.atInfo()
        .setMessage("part session started fresh")
        .addKeyValue("task", taskId)
        .addKeyValue("key", part.id())
        .addKeyValue("cause", FreshReason.CONTEXT_LIMIT.cause())
        .log();
  }
}
