package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.service.session.SessionRoles;
import dev.jagt.orchestrator.service.worktree.FileStamps;
import dev.jagt.orchestrator.task.TaskState;
import java.nio.file.Path;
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
    return SessionPhase.cold(
        task.work().session(),
        roles.of(task).transcript(),
        configService.load().agent().cacheLifetimeOrDefault());
  }

  public boolean cold(String taskId) {
    return stateService.task(stateService.canonicalTaskId(taskId)).filter(this::cold).isPresent();
  }

  boolean coldWithoutPrompt(String taskId, TaskState task) {
    return cold(task) && !drafts.promptOpen(windows.session(taskId), taskId);
  }

  /** Whether the human has an unsent draft in the task's window. */
  public boolean composing(String taskId) {
    return drafts.composing(windows.session(taskId), taskId);
  }

  /**
   * Whether the session's log was written after {@code millis}; false where it keeps none jagt can
   * find.
   */
  public boolean loggedSince(String taskId, long millis) {
    return stateService
        .task(stateService.canonicalTaskId(taskId))
        .flatMap(taskState ->
            roles
                .of(taskState)
                .transcript()
                .sessionLogOf(Path.of(taskState.placement().worktreePath())))
        .filter(log -> FileStamps.modified(log) > millis)
        .isPresent();
  }
}
