package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.task.session.Session;
import java.util.Optional;

public final class FakeWindowScreen implements WindowScreen {

  private Optional<Session.Command> command = Optional.empty();

  public void running(Session.Command running) {
    command = Optional.of(running);
  }

  @Override
  public Optional<Session.Command> agentCommand(String session, String taskId, long sinceMillis) {
    return command;
  }

  @Override
  public WindowState taskWindowState(String session, String taskId) {
    return WindowState.AGENT_RUNNING;
  }

  @Override
  public Optional<String> screenOf(String session, String taskId) {
    return Optional.of("");
  }

  @Override
  public Optional<String> exitTail(String session, String taskId) {
    return Optional.empty();
  }

  @Override
  public long lastWindowActivityMillis(String session, String taskId) {
    return 0;
  }
}
