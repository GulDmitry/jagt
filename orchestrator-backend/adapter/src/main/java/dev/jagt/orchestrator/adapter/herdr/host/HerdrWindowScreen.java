package dev.jagt.orchestrator.adapter.herdr.host;

import dev.jagt.orchestrator.adapter.herdr.HerdrApi;
import dev.jagt.orchestrator.adapter.herdr.HerdrReads;
import dev.jagt.orchestrator.adapter.process.CommandsInFlight;
import dev.jagt.orchestrator.adapter.process.WindowReads;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.session.Session;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "orchestrator.multiplexer", havingValue = "herdr")
@RequiredArgsConstructor
public class HerdrWindowScreen implements WindowScreen {

  private final HerdrSessions sessions;
  private final HerdrPanes panes;
  private final HerdrApi api;

  @Override
  public Reading<WindowState> taskWindowState(String session, String taskId) {
    return WindowReads.of("taskWindowState", () -> state(session, taskId));
  }

  private Optional<WindowState> state(String session, String taskId) {
    synchronized (sessions.lock()) {
      return sessions
          .find(session, taskId)
          .flatMap(window -> panes.running(session, window))
          .map(running -> running ? WindowState.AGENT_RUNNING : WindowState.DEAD_SHELL);
    }
  }

  @Override
  public Reading<String> exitTail(String session, String taskId) {
    return WindowReads.of(
        "exitTail",
        () -> {
          synchronized (sessions.lock()) {
            return sessions
                .find(session, taskId)
                .flatMap(window -> panes.exitTail(session, window));
          }
        });
  }

  @Override
  public Reading<String> screenOf(String session, String taskId) {
    return WindowReads.of(
        "screenOf",
        () -> {
          synchronized (sessions.lock()) {
            return sessions.find(session, taskId).flatMap(window -> panes.screen(session, window));
          }
        });
  }

  @Override
  public Reading<Session.Command> agentCommand(String session, String taskId, long sinceMillis) {
    return WindowReads.of("agentCommand", () -> inFlight(session, taskId, sinceMillis));
  }

  private Optional<Session.Command> inFlight(String session, String taskId, long sinceMillis) {
    synchronized (sessions.lock()) {
      return sessions
          .find(session, taskId)
          .flatMap(window -> api.ifPaneThere(() -> sessions.reads().processInfo(session, window)))
          .map(info ->
              info.path("foreground_processes")
                  .valueStream()
                  .map(process -> process.path("pid").asLong())
                  .toList())
          .flatMap(roots -> CommandsInFlight.under(roots, sinceMillis));
    }
  }

  @Override
  public Reading<Long> lastWindowActivityMillis(String session, String taskId) {
    return WindowReads.of("lastWindowActivityMillis", () -> activity(session, taskId));
  }

  private Optional<Long> activity(String session, String taskId) {
    synchronized (sessions.lock()) {
      Optional<HerdrReads.Window> window = sessions.find(session, taskId);
      if (window.isEmpty()) {
        sessions.reads().forget(session, taskId, "");
        return Optional.empty();
      }
      return sessions.reads().activityMillis(session, window.get());
    }
  }
}
