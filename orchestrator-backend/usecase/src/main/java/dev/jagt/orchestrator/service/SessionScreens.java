package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.session.SessionRoles;
import dev.jagt.orchestrator.service.session.SessionWindow;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.text.AnsiEscapes;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** What a task's window holds and shows now; nothing here sends a key. */
@Service
@RequiredArgsConstructor
public class SessionScreens {

  private final StateService stateService;
  private final WindowScreen windowScreen;
  private final SessionRoles roles;
  private final AgentWindows windows;

  private TaskState requireTask(String taskId) {
    return stateService.task(taskId).orElseThrow(() -> Refusal.noSuchTask(taskId));
  }

  /** A session that cannot list its windows throws: unknown is never missing. */
  public WindowScreen.WindowState windowState(String taskId) {
    return windowScreen.taskWindowState(windows.session(taskId), taskId);
  }

  /** When the task's window last printed, epoch millis, 0 where it never did. */
  public long printedAt(String taskId) {
    return windowScreen.lastWindowActivityMillis(windows.session(taskId), taskId);
  }

  /** The command the task's agent started since {@code sinceMillis} and still runs, if any. */
  public Optional<Session.Command> agentCommand(String taskId, long sinceMillis) {
    return windowScreen.agentCommand(windows.session(taskId), taskId, sinceMillis);
  }

  /** The window a task's session lives in, whether or not it is open now. */
  public SessionWindow windowOf(String taskId) {
    String id = stateService.canonicalTaskId(taskId);
    requireTask(id);
    return new SessionWindow(windows.session(id), id);
  }

  /**
   * What the task's session shows now, colour codes removed; empty when no window holds it. Changes
   * nothing.
   */
  public Optional<String> screen(String taskId) {
    String id = stateService.canonicalTaskId(taskId);
    requireTask(id);
    return windowScreen
        .screenOf(windows.session(id), id)
        .map(shown -> AnsiEscapes.strip(shown).stripTrailing());
  }

  /**
   * What the task's agent printed last before it exited; empty while it runs or once its window is
   * gone.
   */
  public Optional<String> exitTail(String taskId) {
    return windowScreen.exitTail(windows.session(taskId), taskId);
  }

  /**
   * Why the task's session waits at a prompt jagt never answers; empty where its window shows none.
   * Reads only.
   */
  public Optional<String> unansweredPrompt(String taskId) {
    return windowScreen
        .screenOf(windows.session(taskId), taskId)
        .flatMap(screen ->
            stateService
                .task(taskId)
                .map(task -> roles.of(task).screen())
                .orElseGet(() -> roles.running().screen())
                .unansweredPrompt(screen));
  }
}
