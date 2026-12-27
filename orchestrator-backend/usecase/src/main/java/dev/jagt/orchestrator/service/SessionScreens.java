package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.session.SessionRoles;
import dev.jagt.orchestrator.service.session.SessionWindow;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.text.AnsiEscapes;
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

  /** What the task's window holds; gone when no window holds the task. */
  public Reading<WindowScreen.WindowState> windowState(String taskId) {
    return windowScreen.taskWindowState(windows.session(taskId), taskId);
  }

  /** When the task's window last printed, epoch millis; gone when no window holds the task. */
  public Reading<Long> printedAt(String taskId) {
    return windowScreen.lastWindowActivityMillis(windows.session(taskId), taskId);
  }

  /**
   * The command the task's agent started since {@code sinceMillis} and still runs; gone if none.
   */
  public Reading<Session.Command> agentCommand(String taskId, long sinceMillis) {
    return windowScreen.agentCommand(windows.session(taskId), taskId, sinceMillis);
  }

  /** The window a task's session lives in, whether or not it is open now. */
  public SessionWindow windowOf(String taskId) {
    String id = stateService.canonicalTaskId(taskId);
    requireTask(id);
    return new SessionWindow(windows.session(id), id);
  }

  /**
   * What the task's session shows now, colour codes removed; gone when no window holds it. Changes
   * nothing.
   */
  public Reading<String> screen(String taskId) {
    String id = stateService.canonicalTaskId(taskId);
    requireTask(id);
    return windowScreen
        .screenOf(windows.session(id), id)
        .then(shown -> new Reading.Read<>(AnsiEscapes.strip(shown).stripTrailing()));
  }

  /**
   * What the task's agent printed last before it exited; gone while it runs or once its window is
   * gone.
   */
  public Reading<String> exitTail(String taskId) {
    return windowScreen.exitTail(windows.session(taskId), taskId);
  }

  /**
   * Why the task's session waits at a prompt jagt never answers; gone where its window shows none.
   * Reads only.
   */
  public Reading<String> unansweredPrompt(String taskId) {
    return windowScreen
        .screenOf(windows.session(taskId), taskId)
        .then(screen ->
            stateService
                .task(taskId)
                .map(task -> roles.of(task).screen())
                .orElseGet(() -> roles.running().screen())
                .unansweredPrompt(screen)
                .<Reading<String>>map(Reading.Read::new)
                .orElseGet(Reading.Gone::new));
  }
}
