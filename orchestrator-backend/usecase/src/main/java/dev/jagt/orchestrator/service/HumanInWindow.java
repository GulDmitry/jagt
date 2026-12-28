package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.service.session.SessionRoles;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Reading;
import java.nio.file.Path;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Whether a human holds a task's agent window: a draft, an open question or an open exchange. */
@Service
@RequiredArgsConstructor
class HumanInWindow {

  private final AgentWindows windows;
  private final DraftReads drafts;
  private final StateService stateService;
  private final SessionRoles roles;

  /** An unanswered question of the agent: a fresh window would close it. */
  boolean questionOpen(String taskId) {
    String session = windows.session(taskId);
    return windows.running(session, taskId) && drafts.promptOpen(session, taskId);
  }

  /** A window that is not running, or a task that is gone, holds nobody. */
  boolean holds(String session, String taskId) {
    return windows.running(session, taskId)
        && stateService.task(taskId).isPresent()
        && atWindow(session, taskId);
  }

  private boolean atWindow(String session, String taskId) {
    return drafts.draftScreen(session, taskId).isPresent()
        || drafts.promptOpen(session, taskId)
        || turnOpen(taskId);
  }

  private boolean turnOpen(String taskId) {
    return stateService.task(taskId).filter(this::exchangeOpen).isPresent();
  }

  private boolean exchangeOpen(TaskState task) {
    Reading<Boolean> open =
        roles
            .of(task)
            .transcript()
            .humanExchangeOpen(
                Path.of(task.placement().worktreePath()), Set.of(AgentWindows.NUDGE));
    return open instanceof Reading.Read<Boolean>(Boolean said) && said;
  }
}
