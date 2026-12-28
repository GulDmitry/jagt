package dev.jagt.orchestrator.adapter.tmux.host;

import dev.jagt.orchestrator.adapter.process.CommandsInFlight;
import dev.jagt.orchestrator.adapter.process.WindowReads;
import dev.jagt.orchestrator.adapter.terminal.ExitedWindow;
import dev.jagt.orchestrator.adapter.tmux.TmuxReads;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.session.Session;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(
    name = "orchestrator.multiplexer",
    havingValue = "tmux",
    matchIfMissing = true)
@RequiredArgsConstructor
public class TmuxWindowScreen implements WindowScreen {

  private final TmuxSessions sessions;

  @Override
  public Reading<WindowState> taskWindowState(String session, String taskId) {
    return WindowReads.of("taskWindowState", () -> state(session, taskId));
  }

  private Optional<WindowState> state(String session, String taskId) {
    synchronized (sessions.lock()) {
      return sessions
          .findWindow(session, taskId)
          .map(window -> agentRunning(window) ? WindowState.AGENT_RUNNING : WindowState.DEAD_SHELL);
    }
  }

  @Override
  public Reading<String> screenOf(String session, String taskId) {
    return WindowReads.of("screenOf", () -> screen(session, taskId));
  }

  private Optional<String> screen(String session, String taskId) {
    synchronized (sessions.lock()) {
      var windowId = sessions.find(session, taskId);
      if (windowId.isEmpty()) {
        return Optional.empty();
      }
      var screen =
          sessions
              .processes()
              .run(
                  null,
                  TmuxSessions.TIMEOUT,
                  sessions.tmux("capture-pane", "-p", "-e", "-t", windowId.get()));
      return Optional.of(screen.expectSuccess("tmux capture-pane " + windowId.get()).stdout());
    }
  }

  @Override
  public Reading<String> exitTail(String session, String taskId) {
    return WindowReads.of("exitTail", () -> printedOnExit(session, taskId));
  }

  private Optional<String> printedOnExit(String session, String taskId) {
    synchronized (sessions.lock()) {
      var window = sessions.findWindow(session, taskId);
      if (window.isEmpty() || agentRunning(window.get())) {
        return Optional.empty();
      }
      String shown =
          sessions
              .processes()
              .run(
                  null,
                  TmuxSessions.TIMEOUT,
                  sessions.tmux("capture-pane", "-p", "-t", window.get().id()))
              .expectSuccess("tmux capture-pane " + window.get().id())
              .stdout();
      return ExitedWindow.printedBeforeExit(shown);
    }
  }

  @Override
  public Reading<Long> lastWindowActivityMillis(String session, String taskId) {
    return WindowReads.of(
        "lastWindowActivityMillis",
        () -> {
          synchronized (sessions.lock()) {
            return sessions
                .findWindow(session, taskId)
                .map(window -> window.activitySeconds() * 1000L);
          }
        });
  }

  @Override
  public Reading<Session.Command> agentCommand(String session, String taskId, long sinceMillis) {
    return WindowReads.of(
        "agentCommand",
        () -> {
          synchronized (sessions.lock()) {
            return sessions
                .findWindow(session, taskId)
                .flatMap(window ->
                    CommandsInFlight.under(List.of(Long.parseLong(window.panePid())), sinceMillis));
          }
        });
  }

  private boolean agentRunning(TmuxReads.Window window) {
    return sessions.reads().hasChildren(window.panePid());
  }
}
