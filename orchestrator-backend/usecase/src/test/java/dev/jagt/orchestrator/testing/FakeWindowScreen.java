package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.session.Session;

public final class FakeWindowScreen implements WindowScreen {

  private Reading<Session.Command> command = new Reading.Gone<>();

  public void running(Session.Command running) {
    command = new Reading.Read<>(running);
  }

  @Override
  public Reading<Session.Command> agentCommand(String session, String taskId, long sinceMillis) {
    return command;
  }

  @Override
  public Reading<WindowState> taskWindowState(String session, String taskId) {
    return new Reading.Read<>(WindowState.AGENT_RUNNING);
  }

  @Override
  public Reading<String> screenOf(String session, String taskId) {
    return new Reading.Read<>("");
  }

  @Override
  public Reading<String> exitTail(String session, String taskId) {
    return new Reading.Gone<>();
  }

  @Override
  public Reading<Long> lastWindowActivityMillis(String session, String taskId) {
    return new Reading.Read<>(0L);
  }
}
