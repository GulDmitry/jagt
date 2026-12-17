package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.terminal.WindowScreen;
import java.util.Optional;

public final class FakeWindowScreen implements WindowScreen {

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
