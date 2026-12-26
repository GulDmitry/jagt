package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.session.Liveness;
import dev.jagt.orchestrator.service.session.SessionRoles;
import dev.jagt.orchestrator.service.worktree.FileStamps;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Reading;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** What a task's agent session is doing: how long it has idled, what it logged, what is typed. */
@Service
@RequiredArgsConstructor
public class SessionActivity {

  private final ConfigService configService;
  private final StateService stateService;
  private final SessionRoles roles;
  private final AgentWindows windows;
  private final DraftReads drafts;

  boolean cold(TaskState task) {
    return Liveness.cold(
        task.work().session(),
        roles.of(task).transcript(),
        configService.load().agent().cacheLifetimeOrDefault());
  }

  public boolean cold(String taskId) {
    return stateService.task(stateService.canonicalTaskId(taskId)).filter(this::cold).isPresent();
  }

  private boolean contextPassed(TaskState task) {
    int limit = configService.load().agent().contextLimitOrDefault();
    return limit > 0
        && roles.of(task).transcript().lastContextTokens(Path.of(task.placement().worktreePath()))
            instanceof Reading.Read<Long>(Long tokens)
        && tokens > limit;
  }

  /**
   * Why a prompt from the session logging to {@code promptingLog} belongs to a fresh one; the
   * context limit reads that log alone, so a fresh session is never judged by its predecessor.
   */
  public Optional<FreshReason> freshReason(TaskState task, Optional<Path> promptingLog) {
    if (cold(task)) {
      return Optional.of(FreshReason.COLD_PROMPT);
    }
    int limit = configService.load().agent().contextLimitOrDefault();
    return promptingLog
        .filter(log ->
            limit > 0
                && roles.of(task).transcript().contextTokensOf(log)
                    instanceof Reading.Read<Long>(Long tokens)
                && tokens > limit)
        .map(_ -> FreshReason.CONTEXT_LIMIT);
  }

  /** Why a prompt to the task's session belongs to a fresh one; empty where it does not. */
  public Optional<FreshReason> freshReason(TaskState task) {
    return cold(task) ? Optional.of(FreshReason.COLD_PROMPT) : contextReason(task);
  }

  Optional<FreshReason> contextReason(TaskState task) {
    return contextPassed(task) ? Optional.of(FreshReason.CONTEXT_LIMIT) : Optional.empty();
  }

  Optional<FreshReason> freshReasonWithoutPrompt(String taskId, TaskState task) {
    return drafts.promptOpen(windows.session(taskId), taskId)
        ? Optional.empty()
        : freshReason(task);
  }

  /** The hand-over's clause naming the threshold that sent a prompt to a fresh session. */
  public String handOverClause(FreshReason reason) {
    if (reason == FreshReason.CONTEXT_LIMIT) {
      return "this one's last call held over %d tokens of context"
          .formatted(configService.load().agent().contextLimitOrDefault());
    }
    Duration lifetime = configService.load().agent().cacheLifetimeOrDefault();
    String threshold =
        lifetime.toMinutes() % 60 == 0 ? lifetime.toHours() + "h" : lifetime.toMinutes() + " min";
    return "this one stood idle for over %s, so its cache had expired".formatted(threshold);
  }

  /** Whether the human has an unsent draft in the task's window. */
  public boolean composing(String taskId) {
    return drafts.draftScreen(windows.session(taskId), taskId).isPresent();
  }

  /**
   * Whether the session's log was written after {@code millis}; false where it keeps none jagt can
   * find.
   */
  public boolean loggedSince(String taskId, long millis) {
    return stateService
        .task(stateService.canonicalTaskId(taskId))
        .map(taskState ->
            roles
                .of(taskState)
                .transcript()
                .sessionLogOf(Path.of(taskState.placement().worktreePath())))
        .filter(found ->
            found instanceof Reading.Read<Path>(Path log) && FileStamps.modified(log) > millis)
        .isPresent();
  }
}
