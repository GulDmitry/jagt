package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.terminal.WindowInput;
import java.util.ArrayList;
import java.util.List;

public final class FakeWindowInput implements WindowInput {

  private final List<Typed> typed = new ArrayList<>();

  public List<Typed> typed() {
    return List.copyOf(typed);
  }

  @Override
  public boolean nudgeTaskWindow(String session, String taskId, String message) {
    typed.add(new Typed(taskId, message));
    return true;
  }

  @Override
  public boolean submitTaskWindow(String session, String taskId) {
    return true;
  }

  @Override
  public boolean pressTaskWindow(String session, String taskId, Key key) {
    return true;
  }

  public record Typed(String taskId, String message) {}
}
